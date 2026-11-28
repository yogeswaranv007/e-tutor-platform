package com.etutor.payment;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class TutorCollections {
    private final JdbcClient sql;

    TutorCollections(JdbcClient sql) { this.sql = sql; }

    public long completedNetPaise(UUID tutorId) {
        return sql.sql("""
                SELECT COALESCE(SUM(p.amount_paise-COALESCE((SELECT SUM(r.amount_paise) FROM payment_refunds r
                    WHERE r.payment_id=p.id AND r.status='PROCESSED'),0)),0)
                FROM payment_attempts p JOIN payment_orders o ON o.id=p.order_id JOIN bookings b ON b.id=o.booking_id
                WHERE b.tutor_id=? AND b.status='COMPLETED' AND p.applied
                """).param(tutorId).query(Long.class).single();
    }
}
