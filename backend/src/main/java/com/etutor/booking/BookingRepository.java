package com.etutor.booking;

import com.etutor.availability.BookingConflicts;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class BookingRepository implements BookingConflicts {
    private static final String EFFECTIVE_STATUS = """
            CASE WHEN status = 'PENDING_PAYMENT' AND expires_at <= clock_timestamp()
                 THEN 'EXPIRED' ELSE status END
            """;
    private static final String SELECT = "SELECT bookings.*, " + EFFECTIVE_STATUS + " AS effective_status FROM bookings";
    private final JdbcClient sql;

    BookingRepository(JdbcClient sql) { this.sql = sql; }

    @Override
    public List<Occupied> find(UUID tutorId, Instant from, Instant until) {
        return sql.sql("""
                SELECT starts_at, occupied_until FROM bookings
                WHERE tutor_id = ? AND starts_at < ? AND occupied_until > ?
                  AND (status = 'CONFIRMED' OR status = 'PENDING_PAYMENT' AND expires_at > clock_timestamp())
                """).params(tutorId, utc(until), utc(from)).query((r, i) ->
                    new Occupied(instant(r, "starts_at"), instant(r, "occupied_until"))).list();
    }

    Optional<Booking> replay(UUID student, UUID key) {
        return sql.sql(SELECT + " WHERE student_id = ? AND idempotency_key = ?")
                .params(student, key).query(BookingRepository::map).optional();
    }

    Optional<Booking> get(UUID id) {
        return sql.sql(SELECT + " WHERE id = ?").param(id).query(BookingRepository::map).optional();
    }

    void lock(UUID id) {
        sql.sql("SELECT id FROM bookings WHERE id = ? FOR UPDATE").param(id).query(UUID.class).optional();
    }

    Optional<Booking> owned(UUID id, UUID actor) {
        return sql.sql(SELECT + " WHERE id = ? AND (student_id = ? OR tutor_id = ?)")
                .params(id, actor, actor).query(BookingRepository::map).optional();
    }

    List<Booking> dashboard(UUID actor, boolean tutor, Instant now, boolean history) {
        String owner = tutor ? "tutor_id" : "student_id";
        String scheduled = "(status = 'CONFIRMED' AND ends_at > :now"
                + " OR status = 'PENDING_PAYMENT' AND expires_at > :now)";
        String order = history ? "starts_at DESC, id DESC" : "starts_at, id";
        return sql.sql(SELECT + " WHERE " + owner + " = :actor AND "
                        + (history ? "NOT " : "") + scheduled + " ORDER BY " + order + " LIMIT 5")
                .param("actor", actor).param("now", utc(now)).query(BookingRepository::map).list();
    }

    Booking.Page list(UUID actor, boolean tutor, boolean history, int page, int size) {
        String owner = tutor ? "tutor_id" : "student_id";
        String upcoming = "starts_at > CURRENT_TIMESTAMP AND (" + EFFECTIVE_STATUS + ") IN ('PENDING_PAYMENT','CONFIRMED')";
        String where = " WHERE " + owner + " = ? AND " + (history ? "NOT (" + upcoming + ")" : "(" + upcoming + ")");
        String order = history ? " ORDER BY starts_at DESC, id DESC" : " ORDER BY starts_at, id";
        var records = sql.sql(SELECT + where + order + " LIMIT ? OFFSET ?")
                .params(actor, size, (long) page * size).query(BookingRepository::map).list();
        long total = sql.sql("SELECT count(*) FROM bookings" + where).param(actor).query(Long.class).single();
        return new Booking.Page(records, total, page, size);
    }

    void insert(Booking b, Instant occupiedUntil, UUID key) {
        sql.sql("""
                INSERT INTO bookings (id,student_id,tutor_id,subject_id,student_name,tutor_name,subject_name,timezone,
                    starts_at,ends_at,occupied_until,duration_minutes,price_paise,created_at,expires_at,status,idempotency_key)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,'PENDING_PAYMENT',?)
                """).params(b.id(), b.studentId(), b.tutorId(), b.subjectId(), b.studentName(), b.tutorName(),
                        b.subjectName(), b.timezone(), utc(b.start()), utc(b.end()), utc(occupiedUntil),
                        b.durationMinutes(), b.pricePaise(), utc(b.createdAt()), utc(b.expiresAt()), key).update();
    }

    void expireRelevant(UUID student, UUID tutor) {
        sql.sql("""
                UPDATE bookings SET status = 'EXPIRED' WHERE id IN (
                    SELECT id FROM bookings WHERE status = 'PENDING_PAYMENT'
                      AND expires_at <= clock_timestamp() AND (student_id = ? OR tutor_id = ?)
                    ORDER BY id FOR UPDATE
                )
                """).params(student, tutor).update();
    }

    int expireBatch() {
        return sql.sql("""
                UPDATE bookings SET status = 'EXPIRED' WHERE id IN (
                    SELECT id FROM bookings WHERE status = 'PENDING_PAYMENT' AND expires_at <= clock_timestamp()
                    ORDER BY expires_at, id LIMIT 500 FOR UPDATE SKIP LOCKED
                )
                """).update();
    }

    boolean cancel(UUID id, UUID actor) {
        return sql.sql("""
                UPDATE bookings SET status = 'CANCELLED', cancelled_by = ?, cancelled_at = clock_timestamp()
                WHERE id = ? AND starts_at > clock_timestamp()
                  AND (status = 'CONFIRMED' OR status = 'PENDING_PAYMENT' AND expires_at > clock_timestamp())
                """).params(actor, id).update() == 1;
    }

    boolean confirm(UUID id, int amount) {
        return sql.sql("""
                UPDATE bookings SET status = 'CONFIRMED', confirmed_at = clock_timestamp()
                WHERE id = ? AND status = 'PENDING_PAYMENT' AND price_paise = ? AND expires_at > clock_timestamp()
                """).params(id, amount).update() == 1;
    }

    boolean complete(UUID id) {
        return sql.sql("""
                UPDATE bookings SET status = 'COMPLETED', completed_at = clock_timestamp()
                WHERE id = ? AND status = 'CONFIRMED' AND ends_at <= clock_timestamp()
                """).param(id).update() == 1;
    }

    static OffsetDateTime utc(Instant time) { return time.atOffset(ZoneOffset.UTC); }

    private static Instant instant(ResultSet r, String column) throws SQLException {
        var value = r.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static Booking map(ResultSet r, int row) throws SQLException {
        return new Booking(r.getObject("id", UUID.class), r.getObject("student_id", UUID.class),
                r.getObject("tutor_id", UUID.class), r.getObject("subject_id", UUID.class),
                r.getString("student_name"), r.getString("tutor_name"), r.getString("subject_name"),
                r.getString("timezone"), instant(r, "starts_at"), instant(r, "ends_at"),
                r.getInt("duration_minutes"), r.getInt("price_paise"), instant(r, "created_at"), instant(r, "expires_at"),
                Booking.Status.valueOf(r.getString("effective_status")), instant(r, "confirmed_at"),
                instant(r, "cancelled_at"), r.getObject("cancelled_by", UUID.class), instant(r, "completed_at"));
    }
}
