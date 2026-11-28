package com.etutor.payment;

import com.etutor.AbstractIntegrationTest;
import com.etutor.auth.security.JwtService;
import com.etutor.user.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "app.razorpay.refund-worker-ms=3600000")
@AutoConfigureMockMvc
class PaymentsIntegrationTest extends AbstractIntegrationTest {
    private static final String ORDER = "order_Test123";
    private static final String PAY = "pay_Test123";
    private static final String SIGNATURE = "checkout-test";
    private static final int PRICE = 21288;
    @Autowired MockMvc mvc;
    @Autowired JdbcClient sql;
    @Autowired JwtService jwt;
    @Autowired Payments payments;
    @MockitoBean PaymentGateway gateway;
    private final List<UUID> users = new ArrayList<>();
    private UUID booking;

    @AfterEach
    void cleanup() {
        sql.sql("DELETE FROM payment_webhook_events").update();
        sql.sql("DELETE FROM payment_refunds WHERE payment_id IN (SELECT id FROM payment_attempts WHERE order_id=?)").param(ORDER).update();
        sql.sql("DELETE FROM payment_attempts WHERE order_id=?").param(ORDER).update();
        sql.sql("DELETE FROM payment_orders WHERE id=?").param(ORDER).update();
        if (booking != null) sql.sql("DELETE FROM bookings WHERE id=?").param(booking).update();
        users.forEach(id -> sql.sql("DELETE FROM users WHERE id=?").param(id).update());
    }

    @Test
    void createsOneServerPricedOrderAndVerifiesOnlyOwnedPayment() throws Exception {
        var student = user(Role.STUDENT);
        var tutor = user(Role.TUTOR);
        var stranger = user(Role.STUDENT);
        setup(student,tutor);
        mvc.perform(post("/api/v1/payments/orders").contentType(MediaType.APPLICATION_JSON).content(orderBody()))
                .andExpect(status().isUnauthorized());
        order(stranger).andExpect(status().isNotFound());
        order(tutor).andExpect(status().isForbidden());
        order(student).andExpect(status().isOk()).andExpect(jsonPath("$.amountPaise").value(PRICE));
        order(student).andExpect(status().isOk()).andExpect(jsonPath("$.orderId").value(ORDER));
        mvc.perform(get("/api/v1/payments").header("Authorization", student.token())
                .param("bookingId", booking.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.transactions[0].refunds").isEmpty());
        verify(gateway, times(1)).order(booking, PRICE);
        callback(student, "bogus").andExpect(status().isUnauthorized());
        callback(stranger, SIGNATURE).andExpect(status().isNotFound());
        when(gateway.fetch(PAY)).thenReturn(new PaymentGateway.Payment(PAY,ORDER,PRICE,"INR","authorized"),
                new PaymentGateway.Payment(PAY,ORDER,PRICE,"INR","captured"));
        callback(student, SIGNATURE).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("AUTHORIZED"));
        assertThat(bookingStatus()).isEqualTo("PENDING_PAYMENT");
        callback(student, SIGNATURE).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CAPTURED"));
        assertThat(bookingStatus()).isEqualTo("CONFIRMED");
        mvc.perform(get("/api/v1/payments").header("Authorization", stranger.token()).param("bookingId",booking.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/api/v1/payments").header("Authorization", tutor.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.transactions[0].attempts[0].applied").value(true));
    }

    @Test
    void deduplicatesWebhooksAndNeverRegressesCapturedStatus() throws Exception {
        var student = user(Role.STUDENT);
        setup(student,user(Role.TUTOR));
        order(student).andExpect(status().isOk());
        var captured = payment("captured",PAY);
        webhook("invalid",captured,"bad").andExpect(status().isUnauthorized());
        signed("failed",payment("failed","pay_Failed123")).andExpect(status().isNoContent());
        assertThat(bookingStatus()).isEqualTo("PENDING_PAYMENT");
        signed("capture",captured).andExpect(status().isNoContent());
        signed("capture",captured).andExpect(status().isNoContent());
        signed("another-id",captured).andExpect(status().isNoContent());
        signed("old",payment("authorized",PAY)).andExpect(status().isNoContent());
        assertThat(bookingStatus()).isEqualTo("CONFIRMED");
        assertThat(sql.sql("SELECT count(*) FROM payment_webhook_events").query(Long.class).single()).isEqualTo(3);
        assertThat(sql.sql("SELECT status FROM payment_attempts WHERE id=?").param(PAY).query(String.class).single()).isEqualTo("CAPTURED");
    }

    @Test
    void rollsBackUnprocessableEventAndRetriesRefundForLateCapture() throws Exception {
        var student = user(Role.STUDENT);
        setup(student,user(Role.TUTOR));
        var payload = payment("captured",PAY);
        signed("early",payload).andExpect(status().isConflict());
        assertThat(sql.sql("SELECT count(*) FROM payment_webhook_events").query(Long.class).single()).isZero();
        order(student).andExpect(status().isOk());
        sql.sql("UPDATE bookings SET expires_at=now()-interval '1 minute' WHERE id=?").param(booking).update();
        signed("early",payload).andExpect(status().isNoContent());
        assertThat(bookingStatus()).isIn("PENDING_PAYMENT","EXPIRED");
        var id = sql.sql("SELECT id FROM payment_refunds WHERE payment_id=?").param(PAY).query(UUID.class).single();
        when(gateway.refund(PAY,id,PRICE)).thenThrow(new com.etutor.common.exception.ApiException(
                org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,"Provider unavailable","Try again"))
                .thenReturn(new PaymentGateway.Refund("rfnd_Test123",PAY,PRICE,"pending",id.toString()));
        payments.sendRefund();
        assertThat(refundStatus(id)).isEqualTo("QUEUED");
        sql.sql("UPDATE payment_refunds SET next_attempt_at=now() WHERE id=?").param(id).update();
        payments.sendRefund();
        assertThat(refundStatus(id)).isEqualTo("PENDING");
        signed("refund",refund("processed",id,PRICE)).andExpect(status().isNoContent());
        signed("old-refund",refund("pending",id,PRICE)).andExpect(status().isNoContent());
        assertThat(refundStatus(id)).isEqualTo("PROCESSED");
    }

    @Test
    void retriesSignedRefundDeliveryAndIgnoresDuplicateEventAndPayload() throws Exception {
        var student = user(Role.STUDENT);
        setup(student, user(Role.TUTOR));
        order(student).andExpect(status().isOk());
        sql.sql("UPDATE bookings SET status='EXPIRED', expires_at=now()-interval '1 minute' WHERE id=?")
                .param(booking).update();
        // Stage a captured payment before its refund row exists to exercise the failed delivery and rollback.
        sql.sql("INSERT INTO payment_attempts(id, order_id, status, amount_paise, applied) VALUES (?,?,'CAPTURED',?,false)")
                .params(PAY, ORDER, PRICE).update();
        var refundId = UUID.randomUUID();
        var payload = refund("processed", refundId, PRICE);
        var secret = "fixture-only-webhook-secret";
        var mac = javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        var signature = HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        when(gateway.webhookSignature(any(), anyString())).thenAnswer(invocation ->
                RazorpayGateway.verify(secret, invocation.getArgument(0), invocation.getArgument(1)));

        webhook("refund-delivery", payload, signature).andExpect(status().isConflict());
        assertThat(sql.sql("SELECT count(*) FROM payment_webhook_events").query(Long.class).single()).isZero();
        sql.sql("INSERT INTO payment_refunds(id,payment_id,amount_paise,reason,status) VALUES (?,?,?,?,'PENDING')")
                .params(refundId, PAY, PRICE, "Late capture refund fixture").update();
        webhook("refund-delivery", payload + " ", signature).andExpect(status().isUnauthorized());
        webhook("refund-delivery", payload, signature).andExpect(status().isNoContent());
        assertThat(refundStatus(refundId)).isEqualTo("PROCESSED");
        var rowVersion = sql.sql("SELECT xmin::text FROM payment_refunds WHERE id=?")
                .param(refundId).query(String.class).single();

        webhook("refund-delivery", payload, signature).andExpect(status().isNoContent());
        webhook("refund-same-body", payload, signature).andExpect(status().isNoContent());
        assertThat(sql.sql("SELECT event_id FROM payment_webhook_events").query(String.class).list())
                .containsExactly("refund-delivery");
        assertThat(sql.sql("SELECT id FROM payment_refunds WHERE payment_id=?").param(PAY).query(UUID.class).list())
                .containsExactly(refundId);
        assertThat(sql.sql("SELECT xmin::text FROM payment_refunds WHERE id=?")
                .param(refundId).query(String.class).single()).isEqualTo(rowVersion);
        assertThat(refundStatus(refundId)).isEqualTo("PROCESSED");
        assertThat(bookingStatus()).isEqualTo("EXPIRED");
        assertThat(sql.sql("SELECT applied FROM payment_attempts WHERE id=?").param(PAY).query(Boolean.class).single()).isFalse();
        verify(gateway, never()).refund(anyString(), any(UUID.class), anyInt());
    }

    @Test
    void secondCapturedPaymentQueuesOneRefundAndLeavesOriginalApplied() throws Exception {
        var student = user(Role.STUDENT);
        setup(student, user(Role.TUTOR));
        order(student).andExpect(status().isOk());
        var secondPayment = "pay_Second123";
        signed("original", payment("captured", PAY)).andExpect(status().isNoContent());
        var secondCapture = payment("captured", secondPayment);
        signed("second", secondCapture).andExpect(status().isNoContent());
        signed("second-retry", secondCapture).andExpect(status().isNoContent());
        assertThat(bookingStatus()).isEqualTo("CONFIRMED");
        assertThat(sql.sql("SELECT id FROM payment_attempts WHERE order_id=? AND applied")
                .param(ORDER).query(String.class).list()).containsExactly(PAY);
        assertThat(sql.sql("SELECT amount_paise FROM payment_refunds WHERE payment_id=? AND status='QUEUED'")
                .param(secondPayment).query(Integer.class).list()).containsExactly(PRICE);
    }

    @Test
    void rejectsInvalidWebhookBodiesAndEventIdReuseWithoutStateChanges() throws Exception {
        var student = user(Role.STUDENT);
        setup(student, user(Role.TUTOR));
        order(student).andExpect(status().isOk());
        signed("malformed", "{").andExpect(status().isBadRequest());
        signed("oversize", "x".repeat(262145)).andExpect(status().isPayloadTooLarge());
        signed("wrong-status", payment("authorized", PAY).replace("payment.authorized", "payment.captured"))
                .andExpect(status().isBadRequest());
        signed("same-id", payment("authorized", PAY)).andExpect(status().isNoContent());
        signed("same-id", payment("captured", PAY)).andExpect(status().isConflict());
        assertThat(bookingStatus()).isEqualTo("PENDING_PAYMENT");
        assertThat(sql.sql("SELECT event_id FROM payment_webhook_events").query(String.class).list())
                .containsExactly("same-id");
    }

    @Test
    void mismatchedCapturedAmountIsRefundedWithoutConfirmingBooking() throws Exception {
        var student = user(Role.STUDENT);
        setup(student, user(Role.TUTOR));
        order(student).andExpect(status().isOk());
        signed("different-amount", payment("captured", PAY).replace("\"amount\":" + PRICE,
                "\"amount\":" + (PRICE - 100))).andExpect(status().isNoContent());
        assertThat(bookingStatus()).isEqualTo("PENDING_PAYMENT");
        assertThat(sql.sql("SELECT amount_paise FROM payment_refunds WHERE payment_id=? AND status='QUEUED'")
                .param(PAY).query(Integer.class).list()).containsExactly(PRICE - 100);
    }

    @Test
    void cancellationRefundRequiresAdminAndSupportsPartialApproval() throws Exception {
        var student = user(Role.STUDENT);
        var tutor = user(Role.TUTOR);
        var admin = user(Role.ADMIN);
        var stranger = user(Role.STUDENT);
        setup(student,tutor);
        order(student).andExpect(status().isOk());
        signed("capture",payment("captured",PAY)).andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/bookings/"+booking+"/cancel").header("Authorization",tutor.token())).andExpect(status().isOk());
        var id = UUID.randomUUID();
        var path = "/api/v1/payments/bookings/"+booking+"/refund-requests";
        mvc.perform(post(path).header("Authorization",stranger.token())
                .header("Idempotency-Key",id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Session cancelled\"}")).andExpect(status().isNotFound());
        for (int repeat=0;repeat<2;repeat++) mvc.perform(post(path).header("Authorization",student.token())
                .header("Idempotency-Key",id).contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Session cancelled\"}"))
                .andExpect(status().isAccepted());
        assertThat(refundStatus(id)).isEqualTo("REQUESTED");
        var approve = "/api/v1/payments/refunds/"+id+"/approve";
        mvc.perform(post(approve).header("Authorization",tutor.token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountPaise\":10000}")).andExpect(status().isForbidden());
        mvc.perform(post(approve).header("Authorization",admin.token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountPaise\":" + (PRICE + 1) + "}")).andExpect(status().isBadRequest());
        mvc.perform(post(approve).header("Authorization",admin.token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountPaise\":10000}")).andExpect(status().isAccepted());
        when(gateway.refund(PAY,id,10000)).thenReturn(new PaymentGateway.Refund("rfnd_Test123",PAY,10000,"processed",id.toString()));
        payments.sendRefund();
        assertThat(refundStatus(id)).isEqualTo("PROCESSED");
    }

    private void setup(Account student, Account tutor) {
        booking=UUID.randomUUID();
        sql.sql("""
                INSERT INTO bookings(id,student_id,tutor_id,subject_id,student_name,tutor_name,subject_name,timezone,
                    starts_at,ends_at,occupied_until,duration_minutes,price_paise,created_at,expires_at,status,idempotency_key)
                VALUES (?,?,?,'10000000-0000-0000-0000-000000000001','Student','Tutor','Mathematics','UTC',
                    now()+interval '1 hour',now()+interval '90 minutes',now()+interval '90 minutes',30,?,
                    now()-interval '2 minutes',now()+interval '10 minutes','PENDING_PAYMENT',?)
                """).params(booking,student.id(),tutor.id(),PRICE,UUID.randomUUID()).update();
        when(gateway.enabled()).thenReturn(true);
        when(gateway.publicKey()).thenReturn("local-test-public-id");
        when(gateway.order(booking,PRICE)).thenReturn(ORDER);
        when(gateway.checkoutSignature(ORDER,PAY,SIGNATURE)).thenReturn(true);
        when(gateway.webhookSignature(any(),eq("test-signed"))).thenReturn(true);
    }

    private String orderBody() { return "{\"bookingId\":\""+booking+"\",\"amountPaise\":1}"; }
    private org.springframework.test.web.servlet.ResultActions order(Account student) throws Exception {
        return mvc.perform(post("/api/v1/payments/orders").header("Authorization",student.token())
                .contentType(MediaType.APPLICATION_JSON).content(orderBody()));
    }

    private org.springframework.test.web.servlet.ResultActions callback(Account student,String signature) throws Exception {
        return mvc.perform(post("/api/v1/payments/verify").header("Authorization",student.token()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"orderId":"%s","paymentId":"%s","signature":"%s"}
                    """.formatted(ORDER,PAY,signature)));
    }

    private org.springframework.test.web.servlet.ResultActions signed(String id,String body) throws Exception { return webhook(id,body,"test-signed"); }
    private org.springframework.test.web.servlet.ResultActions webhook(String id,String body,String signature) throws Exception {
        return mvc.perform(post("/api/v1/webhooks/razorpay").header("X-Razorpay-Event-Id",id)
                .header("X-Razorpay-Signature",signature).contentType(MediaType.APPLICATION_JSON).content(body.getBytes(StandardCharsets.UTF_8)));
    }

    private static String payment(String status,String payment) {
        return """
                {"event":"payment.%s","payload":{"payment":{"entity":{"id":"%s","order_id":"%s",
                "currency":"INR","amount":%d,"status":"%s"}}}}
                """.formatted(status,payment,ORDER,PRICE,status);
    }

    private static String refund(String state,UUID id,int amount) {
        return """
                {"event":"refund.%s","payload":{"refund":{"entity":{"id":"rfnd_Test123","payment_id":"%s",
                "amount":%d,"receipt":"%s","status":"%s"}}}}
                """.formatted(state.equals("pending") ? "created" : state,PAY,amount,id,state);
    }

    private String bookingStatus() { return sql.sql("SELECT status FROM bookings WHERE id=?").param(booking).query(String.class).single(); }
    private String refundStatus(UUID id) { return sql.sql("SELECT status FROM payment_refunds WHERE id=?").param(id).query(String.class).single(); }

    private Account user(Role role) {
        UUID id = UUID.randomUUID();
        users.add(id);
        String email = id+"@example.test";
        sql.sql("INSERT INTO users(id,email,username,password_hash,role) VALUES (?,?,?,?,?)").params(id,email,id.toString(),"unused",role.name()).update();
        return new Account(id,"Bearer "+jwt.generateAccessToken(id,email,id.toString(),role));
    }

    private record Account(UUID id,String token) {}
}
