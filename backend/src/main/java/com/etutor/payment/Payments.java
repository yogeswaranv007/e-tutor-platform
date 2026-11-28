package com.etutor.payment;

import com.etutor.booking.BookingLifecycle;
import com.etutor.common.exception.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.security.MessageDigest;
import java.util.*;

@Service
class Payments {
    private final JdbcClient sql;
    private final PaymentGateway gateway;
    private final BookingLifecycle bookings;
    private final ObjectMapper json;
    private final TutorCollections collections;

    Payments(JdbcClient sql, PaymentGateway gateway, BookingLifecycle bookings, ObjectMapper json,
             TutorCollections collections) {
        this.sql = sql;
        this.gateway = gateway;
        this.bookings = bookings;
        this.json = json;
        this.collections = collections;
    }

    record Checkout(String orderId, String keyId, int amountPaise, String currency) {}
    record Order(String id, UUID booking, int amount) {}
    record Ledger(List<Map<String, Object>> transactions, long completedNetPaise, long total, int page) {}
    private record Attempt(String order, int amount, String status, boolean applied) {}

    @Transactional
    public Checkout order(UUID booking, UUID student) {
        if (!gateway.enabled()) throw new ApiException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                "Checkout unavailable", "Razorpay checkout is not configured.");
        sql.sql("SELECT id FROM bookings WHERE id = ? AND student_id = ? FOR UPDATE")
                .params(booking, student).query(UUID.class).optional().orElseThrow(Payments::missing);
        int amount = sql.sql("""
                SELECT price_paise FROM bookings WHERE id = ? AND status = 'PENDING_PAYMENT'
                    AND expires_at > clock_timestamp()
                """).param(booking).query(Integer.class).optional()
                .orElseThrow(() -> new ConflictException("This hold is no longer payable"));
        String order = sql.sql("SELECT id FROM payment_orders WHERE booking_id = ?").param(booking)
                .query(String.class).optional().orElseGet(() -> {
                    String id = gateway.order(booking, amount);
                    sql.sql("INSERT INTO payment_orders(id,booking_id,amount_paise) VALUES (?,?,?)")
                            .params(id, booking, amount).update();
                    return id;
                });
        return new Checkout(order, gateway.publicKey(), amount, "INR");
    }

    @Transactional
    public String verify(UUID student, String order, String payment, String signature) {
        var saved = sql.sql("""
                SELECT o.id FROM payment_orders o JOIN bookings b ON b.id = o.booking_id
                WHERE o.id = ? AND b.student_id = ?
                """).params(order, student).query(String.class).optional().orElseThrow(Payments::missing);
        if (!gateway.checkoutSignature(saved, payment, signature)) throw invalidSignature();
        var fetched = gateway.fetch(payment);
        if (!fetched.id().equals(payment) || !fetched.order().equals(saved)) throw invalidSignature();
        return apply(fetched);
    }

    @Transactional
    public void webhook(String eventId, byte[] body, String signature) {
        if (body.length > 262144) throw new BadRequestException("Webhook payload is too large");
        if (!gateway.webhookSignature(body, signature)) throw invalidSignature();
        tools.jackson.databind.JsonNode root;
        try { root = json.readTree(body); }
        catch (tools.jackson.core.JacksonException ex) { throw new BadRequestException("Malformed webhook payload"); }
        String event = root.path("event").asString();
        if (event.isBlank() || event.length() > 80 || eventId.isBlank() || eventId.length() > 128) {
            throw new BadRequestException("Invalid webhook event");
        }
        int inserted = sql.sql("""
                INSERT INTO payment_webhook_events(event_id,event_type,body_digest) VALUES (?,?,?) ON CONFLICT DO NOTHING
                """).params(eventId, event, digest(body)).update();
        if (inserted == 0) {
            var prior = sql.sql("SELECT body_digest FROM payment_webhook_events WHERE event_id = ?")
                    .param(eventId).query(String.class).optional();
            if (prior.isPresent() && !prior.get().equals(digest(body))) throw new ConflictException("Webhook event ID was reused");
            return;
        }
        if (Set.of("payment.authorized", "payment.captured", "payment.failed").contains(event)) {
            var p = RazorpayGateway.payment(root.path("payload").path("payment").path("entity"));
            if (!event.equals("payment." + p.status())) throw new BadRequestException("Unexpected payment event status");
            apply(p);
        } else if (Set.of("refund.created", "refund.processed", "refund.failed").contains(event)) {
            updateRefund(RazorpayGateway.refundEntity(root.path("payload").path("refund").path("entity")));
        }
    }

    private String apply(PaymentGateway.Payment payment) {
        if (!payment.id().matches("pay_[A-Za-z0-9]{1,64}") || payment.amount() <= 0 || !"INR".equals(payment.currency())) {
            throw new BadRequestException("Invalid payment details");
        }
        Order order = sql.sql("SELECT id, booking_id, amount_paise FROM payment_orders WHERE id = ? FOR UPDATE")
                .param(payment.order()).query((r, i) -> new Order(r.getString(1), r.getObject(2, UUID.class), r.getInt(3)))
                .optional().orElseThrow(() -> new ConflictException("Payment order is not recorded yet"));
        var previous = sql.sql("SELECT order_id,amount_paise,status,applied FROM payment_attempts WHERE id = ?")
                .param(payment.id()).query((r, i) -> new Attempt(r.getString(1), r.getInt(2), r.getString(3), r.getBoolean(4))).optional();
        if (previous.isPresent()) {
            var attempt = previous.get();
            if (!attempt.order().equals(order.id()) || attempt.amount() != payment.amount()) {
                throw new ConflictException("Provider payment details changed");
            }
            if (attempt.status().equals("CAPTURED")) return "CAPTURED";
            if (attempt.status().equals("FAILED") && !payment.status().equals("captured")) return "FAILED";
        }
        String status = payment.status().toUpperCase(Locale.ROOT);
        if (!Set.of("AUTHORIZED", "FAILED", "CAPTURED").contains(status)) return "PENDING";
        boolean applied = status.equals("CAPTURED") && payment.amount() == order.amount()
                && bookings.applyVerifiedCapture(order.booking(), payment.amount());
        sql.sql("""
                INSERT INTO payment_attempts(id,order_id,amount_paise,status,applied) VALUES (?,?,?,?,?)
                ON CONFLICT (id) DO UPDATE SET status=EXCLUDED.status,applied=EXCLUDED.applied,updated_at=now()
                """).params(payment.id(), order.id(), payment.amount(), status, applied).update();
        if (status.equals("CAPTURED") && !applied) {
            queue(payment.id(), payment.amount(), "Capture could not be applied to its booking");
        }
        return status;
    }

    @Transactional
    public void requestRefund(UUID student, UUID booking, UUID key, String reason) {
        String payment = sql.sql("""
                SELECT p.id FROM payment_attempts p JOIN payment_orders o ON o.id=p.order_id
                JOIN bookings b ON b.id=o.booking_id
                WHERE b.id=? AND b.student_id=? AND p.applied AND b.status='CANCELLED' FOR UPDATE OF p
                """).params(booking, student).query(String.class).optional().orElseThrow(Payments::missing);
        var replay = sql.sql("SELECT payment_id,requested_by,reason FROM payment_refunds WHERE id=?")
                .param(key).query().listOfRows().stream().findFirst();
        if (replay.isPresent()) {
            var previous = replay.get();
            if (payment.equals(previous.get("payment_id")) && student.equals(previous.get("requested_by"))
                    && reason.strip().equals(previous.get("reason"))) return;
            throw new ConflictException("Refund request key was already used");
        }
        int inserted = sql.sql("""
                INSERT INTO payment_refunds(id,payment_id,amount_paise,reason,requested_by,status)
                SELECT ?,p.id,p.amount_paise-COALESCE((SELECT SUM(r.amount_paise) FROM payment_refunds r
                WHERE r.payment_id=p.id AND r.status IN ('QUEUED','PENDING','PROCESSED')),0),?,?,'REQUESTED'
                FROM payment_attempts p WHERE p.id=? AND p.amount_paise >
                COALESCE((SELECT SUM(r.amount_paise) FROM payment_refunds r WHERE r.payment_id=p.id
                    AND r.status IN ('QUEUED','PENDING','PROCESSED')),0)
                ON CONFLICT DO NOTHING
                """).params(key, reason.strip(), student, payment).update();
        if (inserted == 0) throw new ConflictException("A refund is already under review or no captured amount remains");
    }

    public List<Map<String,Object>> refundRequests(int page) {
        if (page < 0 || page > 10000) throw new BadRequestException("Invalid refund page");
        return sql.sql("""
                SELECT r.id,r.amount_paise,r.reason,r.created_at,o.booking_id
                FROM payment_refunds r JOIN payment_attempts p ON p.id=r.payment_id
                JOIN payment_orders o ON o.id=p.order_id
                WHERE r.status='REQUESTED' ORDER BY r.created_at,r.id LIMIT 20 OFFSET ?
                """).param(page*20).query().listOfRows();
    }

    @Transactional
    public void approve(UUID admin, UUID id, int amount) {
        String payment = sql.sql("SELECT payment_id FROM payment_refunds WHERE id=?")
                .param(id).query(String.class).optional().orElseThrow(Payments::missing);
        sql.sql("SELECT id FROM payment_attempts WHERE id=? FOR UPDATE").param(payment).query(String.class).single();
        var refund = sql.sql("SELECT status,amount_paise FROM payment_refunds WHERE id=? FOR UPDATE").param(id).query().singleRow();
        if (!"REQUESTED".equals(refund.get("status"))) {
            if (amount == ((Number) refund.get("amount_paise")).intValue() && !"FAILED".equals(refund.get("status"))) return;
            throw new ConflictException("Refund review has already finished");
        }
        long remaining = sql.sql("""
                SELECT p.amount_paise-COALESCE((SELECT SUM(r.amount_paise) FROM payment_refunds r
                   WHERE r.payment_id=p.id AND r.status IN ('QUEUED','PENDING','PROCESSED')),0)
                FROM payment_attempts p WHERE p.id=?
                """).param(payment).query(Long.class).single();
        if (amount > remaining) throw new BadRequestException("Refund exceeds the remaining captured amount");
        sql.sql("UPDATE payment_refunds SET status='QUEUED', amount_paise=?, approved_by=? WHERE id=?")
                .params(amount, admin, id).update();
    }

    private void queue(String payment, int amount, String reason) {
        sql.sql("INSERT INTO payment_refunds(id,payment_id,amount_paise,reason,status) VALUES (?,?,?,?,'QUEUED')")
                .params(UUID.randomUUID(), payment, amount, reason).update();
    }

    @Transactional
    public void sendRefund() {
        if (!gateway.enabled()) return;
        var queued = sql.sql("""
                SELECT id,payment_id,amount_paise FROM payment_refunds
                WHERE status='QUEUED' AND next_attempt_at <= now()
                ORDER BY next_attempt_at LIMIT 1 FOR UPDATE SKIP LOCKED
                """).query().listOfRows().stream().findFirst();
        if (queued.isEmpty()) return;
        var row = queued.get();
        UUID id = (UUID) row.get("id");
        try {
            var reply = gateway.refund((String) row.get("payment_id"), id, ((Number) row.get("amount_paise")).intValue());
            if (!id.toString().equals(reply.receipt())) throw new ConflictException("Unexpected provider refund receipt");
            updateRefund(reply);
        } catch (ApiException ex) {
            sql.sql("UPDATE payment_refunds SET next_attempt_at=now()+interval '1 minute' WHERE id=?").param(id).update();
        }
    }

    private void updateRefund(PaymentGateway.Refund reply) {
        UUID id;
        try { id = UUID.fromString(reply.receipt()); }
        catch (IllegalArgumentException ex) {
            var match = sql.sql("SELECT id FROM payment_refunds WHERE provider_id=?")
                    .param(reply.id()).query(UUID.class).optional();
            if (match.isEmpty()) return;
            id = match.get();
        }
        String status = reply.status().toUpperCase(Locale.ROOT);
        if (!Set.of("PENDING", "PROCESSED", "FAILED").contains(status) || !reply.id().matches("rfnd_[A-Za-z0-9]{1,64}")) {
            throw new BadRequestException("Invalid refund details");
        }
        var current = sql.sql("""
                SELECT status,provider_id FROM payment_refunds WHERE id=? AND payment_id=? AND amount_paise=? FOR UPDATE
                """).params(id, reply.payment(), reply.amount()).query().listOfRows().stream().findFirst();
        if (current.isEmpty()) throw new ConflictException("Refund is not recorded yet");
        var row = current.get();
        if ("REQUESTED".equals(row.get("status")) || row.get("provider_id") != null && !reply.id().equals(row.get("provider_id"))) {
            throw new ConflictException("Provider refund details changed");
        }
        sql.sql("""
                UPDATE payment_refunds SET provider_id=?,status=? WHERE id=? AND status <> 'PROCESSED'
                   AND (status <> 'FAILED' OR ? = 'PROCESSED')
                """).params(reply.id(), status, id, status).update();
    }

    @Transactional(readOnly = true)
    public Ledger ledger(UUID actor, boolean tutor, UUID booking, int page) {
        if (page < 0 || page > 10000) throw new BadRequestException("Invalid transaction page");
        String ownership = tutor ? "b.tutor_id" : "b.student_id";
        String scope = " FROM payment_orders o JOIN bookings b ON b.id=o.booking_id WHERE " + ownership + "=:actor"
                + (booking == null ? "" : " AND b.id=:booking");
        Map<String,Object> params = booking == null ? Map.of("actor",actor) : Map.of("actor",actor,"booking",booking);
        var orders = sql.sql("""
                SELECT o.id AS order_id,b.id AS booking_id,b.status AS booking_status, b.subject_name,
                  b.tutor_name,b.student_name,o.amount_paise,o.created_at
                """ + scope + " ORDER BY o.created_at DESC, o.id DESC LIMIT 20 OFFSET :offset")
                .params(params).param("offset", page*20).query().listOfRows();
        var transactions = orders.stream().map(order -> {
            Map<String,Object> result = new LinkedHashMap<>(order);
            result.put("attempts", sql.sql("""
                    SELECT id,status,applied,amount_paise,updated_at FROM payment_attempts
                    WHERE order_id=? ORDER BY updated_at DESC,id
                    """).param(order.get("order_id")).query().listOfRows());
            result.put("refunds", sql.sql("""
                    SELECT r.id,r.payment_id,r.provider_id,r.amount_paise,r.status,r.created_at
                    """ + (tutor ? "" : ",r.reason\n") + """
                    FROM payment_refunds r JOIN payment_attempts p ON p.id=r.payment_id
                    WHERE p.order_id=? ORDER BY r.created_at DESC,r.id
                    """).param(order.get("order_id")).query().listOfRows());
            return result;
        }).toList();
        long total = sql.sql("SELECT count(*)" + scope).params(params).query(Long.class).single();
        long net = tutor ? collections.completedNetPaise(actor) : 0;
        return new Ledger(transactions, net, total, page);
    }

    private static String digest(byte[] body) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body)); }
        catch (java.security.NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }

    private static ResourceNotFoundException missing() { return new ResourceNotFoundException("Transaction not found or not eligible"); }
    private static UnauthorizedException invalidSignature() { return new UnauthorizedException("Invalid payment signature"); }
}
