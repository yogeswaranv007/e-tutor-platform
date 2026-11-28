package com.etutor.booking;

import com.etutor.AbstractIntegrationTest;
import com.etutor.auth.security.JwtService;
import com.etutor.common.exception.ConflictException;
import com.etutor.user.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;

import java.time.*;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class BookingIntegrationTest extends AbstractIntegrationTest {
    private static final String API = "/api/v1/bookings";
    private static final UUID MATH = UUID.fromString("10000000-0000-0000-0000-000000000001");
    @Autowired MockMvc mvc;
    @Autowired JdbcClient sql;
    @Autowired JwtService jwt;
    @Autowired ObjectMapper json;
    @Autowired BookingLifecycle lifecycle;
    @Autowired BookingRepository repository;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactions;
    private final java.util.List<UUID> accounts = new java.util.ArrayList<>();

    @AfterEach
    void deleteTestRecords() {
        for (UUID id : accounts) {
            sql.sql("DELETE FROM bookings WHERE student_id = ? OR tutor_id = ?").params(id, id).update();
            sql.sql("DELETE FROM users WHERE id = ?").param(id).update();
        }
    }

    @Test
    void createsSnapshotsAndSupportsReplayHistoryAndParticipantCancellation() throws Exception {
        var tutor = account(Role.TUTOR);
        var student = account(Role.STUDENT);
        var other = account(Role.TUTOR);
        var start = schedule(tutor, 30, 0, 540);
        var key = UUID.randomUUID();
        var id = id(reserve(student, tutor, key, start, 30, 25000).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.timezone").value("America/New_York"))
                .andExpect(jsonPath("$.subjectName").value("Mathematics")));
        assertThat(id(reserve(student, tutor, key, start, 30, 25000).andExpect(status().isOk()))).isEqualTo(id);
        reserve(student, tutor, key, start.plusSeconds(1800), 30, 25000).andExpect(status().isConflict());
        reserve(student, tutor, UUID.randomUUID(), start, 30, 25000).andExpect(status().isConflict());
        sql.sql("UPDATE tutor_profiles SET full_name = 'Renamed', hourly_rate_paise = 10000 WHERE user_id = ?")
                .param(tutor.id()).update();
        mvc.perform(get(API).header("Authorization", tutor.token())).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1));
        mvc.perform(get(API + "/" + id).header("Authorization", tutor.token())).andExpect(status().isOk())
                .andExpect(jsonPath("$.tutorName").value("Tutor Original"))
                .andExpect(jsonPath("$.pricePaise").value(25000));
        mvc.perform(get(API + "/" + id).header("Authorization", other.token())).andExpect(status().isNotFound());
        mvc.perform(post(API + "/" + id + "/cancel").header("Authorization", other.token())).andExpect(status().isNotFound());
        mvc.perform(post(API + "/" + id + "/cancel").header("Authorization", tutor.token())).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED")).andExpect(jsonPath("$.cancelledBy").value(tutor.id().toString()));
        mvc.perform(post(API + "/" + id + "/cancel").header("Authorization", student.token())).andExpect(status().isConflict());
        mvc.perform(get(API).param("history", "true").param("size", "1").header("Authorization", student.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.bookings[0].status").value("CANCELLED"));
    }

    @Test
    void requestsRejectInvalidOwnerSlotDurationAndPrice() throws Exception {
        var tutor = account(Role.TUTOR);
        var student = account(Role.STUDENT);
        var start = schedule(tutor, 30, 0, 540);
        mvc.perform(get(API)).andExpect(status().isUnauthorized());
        mvc.perform(post(API).header("Authorization", student.token()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new Booking.Request(tutor.id(), MATH, start, 30, 25000))))
                .andExpect(status().isBadRequest());
        reserve(tutor, tutor, UUID.randomUUID(), start, 30, 25000).andExpect(status().isForbidden());
        reserve(student, new Account(student.id(), ""), UUID.randomUUID(), start, 30, 25000).andExpect(status().isBadRequest());
        reserve(student, tutor, UUID.randomUUID(), start.minusSeconds(60), 30, 25000).andExpect(status().isConflict());
        reserve(student, tutor, UUID.randomUUID(), Instant.EPOCH, 30, 25000).andExpect(status().isConflict());
        reserve(student, tutor, UUID.randomUUID(), start, 30, 1).andExpect(status().isConflict());
        reserve(student, tutor, UUID.randomUUID(), start, 60, 25000).andExpect(status().isConflict());
        sql.sql("UPDATE users SET enabled = false WHERE id = ?").param(tutor.id()).update();
        reserve(student, tutor, UUID.randomUUID(), start, 30, 25000).andExpect(status().isNotFound());
    }

    @Test
    void concurrentRequestsHaveOneWinnerAndAdjacentSlotsRemainAvailable() throws Exception {
        var tutor = account(Role.TUTOR);
        var a = account(Role.STUDENT);
        var b = account(Role.STUDENT);
        var start = schedule(tutor, 30, 0, 540);
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var gate = new CountDownLatch(1);
            var first = pool.submit(() -> { gate.await(); return statusCode(a, tutor, start); });
            var second = pool.submit(() -> { gate.await(); return statusCode(b, tutor, start); });
            gate.countDown();
            assertThat(java.util.List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 409);
        }
        // Changing the grid creates a valid local start that still overlaps the existing hold.
        schedule(tutor, 30, 0, 555);
        reserve(b, tutor, UUID.randomUUID(), start.plusSeconds(900), 30, 25000).andExpect(status().isConflict());
        schedule(tutor, 30, 0, 540);
        reserve(b, tutor, UUID.randomUUID(), start.plusSeconds(1800), 30, 25000).andExpect(status().isCreated());
        assertThatThrownBy(() -> sql.sql("""
            INSERT INTO bookings SELECT gen_random_uuid(), ?, tutor_id, subject_id, student_name, tutor_name,
                subject_name, timezone, starts_at + interval '5 minutes', ends_at + interval '5 minutes',
                occupied_until + interval '5 minutes', duration_minutes, price_paise, created_at, expires_at,
                status, gen_random_uuid(), confirmed_at, cancelled_at, cancelled_by, completed_at
            FROM bookings WHERE tutor_id = ? AND starts_at = ?
            """).params(account(Role.STUDENT).id(), tutor.id(), BookingRepository.utc(start)).update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void elapsedHoldRestoresSlotsAndLatePaymentCannotConfirmIt() throws Exception {
        var tutor = account(Role.TUTOR);
        var student = account(Role.STUDENT);
        var start = schedule(tutor, 30, 15, 540);
        var first = id(reserve(student, tutor, UUID.randomUUID(), start, 30, 25000).andExpect(status().isCreated()));
        assertThat(repository.find(tutor.id(), start, start.plusSeconds(3600))).hasSize(1);
        assertThatThrownBy(() -> lifecycle.completeSession(first)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> lifecycle.confirmVerifiedPayment(first, 1)).isInstanceOf(ConflictException.class);
        sql.sql("""
                UPDATE bookings SET created_at = clock_timestamp() - interval '2 minutes',
                expires_at = clock_timestamp() - interval '1 minute' WHERE id = ?
                """).param(first).update();
        mvc.perform(get(API + "/" + first).header("Authorization", student.token())).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXPIRED"));
        assertThat(repository.find(tutor.id(), start, start.plusSeconds(3600))).isEmpty();
        assertThatThrownBy(() -> lifecycle.confirmVerifiedPayment(first, 25000)).isInstanceOf(ConflictException.class);
        var second = id(reserve(student, tutor, UUID.randomUUID(), start, 30, 25000).andExpect(status().isCreated()));
        lifecycle.confirmVerifiedPayment(second, 25000);
        assertThatThrownBy(() -> lifecycle.completeSession(second)).isInstanceOf(ConflictException.class);
        repository.expireBatch();
        assertThat(repository.get(second).orElseThrow().status()).isEqualTo(Booking.Status.CONFIRMED);
    }

    @Test
    void expiryAndVerifiedPaymentCannotBothTransitionTheSameHold() throws Exception {
        var tutor = account(Role.TUTOR);
        var student = account(Role.STUDENT);
        var start = schedule(tutor, 30, 0, 540);
        var id = id(reserve(student, tutor, UUID.randomUUID(), start, 30, 25000).andExpect(status().isCreated()));
        var transaction = new org.springframework.transaction.support.TransactionTemplate(transactions);
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var paymentStarted = new CountDownLatch(1);
            var payment = transaction.execute(ignored -> {
                repository.lock(id);
                var task = pool.submit(() -> {
                    paymentStarted.countDown();
                    lifecycle.confirmVerifiedPayment(id, 25000);
                });
                try {
                    assertThat(paymentStarted.await(5, TimeUnit.SECONDS)).isTrue();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(ex);
                }
                sql.sql("""
                        UPDATE bookings SET created_at = clock_timestamp() - interval '2 minutes',
                        expires_at = clock_timestamp() - interval '1 minute' WHERE id = ?
                        """).param(id).update();
                return task;
            });
            var expiry = pool.submit(repository::expireBatch);
            assertThatThrownBy(() -> payment.get(10, TimeUnit.SECONDS)).hasCauseInstanceOf(ConflictException.class);
            expiry.get(10, TimeUnit.SECONDS);
            repository.expireBatch();
            assertThat(repository.get(id).orElseThrow().status()).isEqualTo(Booking.Status.EXPIRED);
        }
    }

    private int statusCode(Account student, Account tutor, Instant start) throws Exception {
        return reserve(student, tutor, UUID.randomUUID(), start, 30, 25000).andReturn().getResponse().getStatus();
    }

    private ResultActions reserve(Account student, Account tutor, UUID key, Instant start, int duration, int price) throws Exception {
        return mvc.perform(post(API).header("Authorization", student.token()).header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new Booking.Request(tutor.id(), MATH, start, duration, price))));
    }

    private UUID id(ResultActions result) throws Exception {
        return UUID.fromString(json.readTree(result.andReturn().getResponse().getContentAsString()).get("id").asString());
    }

    private Instant schedule(Account tutor, int duration, int buffer, int startMinute) {
        var zone = ZoneId.of("America/New_York");
        var target = LocalDate.now(zone).plusDays(2);
        sql.sql("""
                INSERT INTO tutor_schedules VALUES (?, ?, ?, 1)
                ON CONFLICT (tutor_id) DO UPDATE SET duration_minutes = EXCLUDED.duration_minutes,
                    buffer_minutes = EXCLUDED.buffer_minutes
                """).params(tutor.id(), duration, buffer).update();
        var day = sql.sql("""
                INSERT INTO tutor_schedule_days (id,tutor_id,exception_date) VALUES (gen_random_uuid(),?,?)
                ON CONFLICT (tutor_id,exception_date) DO UPDATE SET exception_date = EXCLUDED.exception_date RETURNING id
                """).params(tutor.id(), target).query(UUID.class).single();
        sql.sql("DELETE FROM tutor_schedule_windows WHERE day_id = ?").param(day).update();
        sql.sql("INSERT INTO tutor_schedule_windows VALUES (?, ?, 720)").params(day, startMinute).update();
        return target.atStartOfDay(zone).plusMinutes(startMinute).toInstant();
    }

    private Account account(Role role) {
        var id = UUID.randomUUID();
        accounts.add(id);
        String name = id.toString();
        sql.sql("INSERT INTO users (id,email,username,password_hash,role) VALUES (?,?,?,?,?)")
                .params(id, name + "@example.test", name, "unused", role.name()).update();
        if (role == Role.TUTOR) {
            var profile = UUID.randomUUID();
            sql.sql("""
                    INSERT INTO tutor_profiles (id,user_id,full_name,professional_bio,qualifications,
                    years_experience,languages,hourly_rate_paise,timezone)
                    VALUES (?,?,'Tutor Original','Mathematics tutoring','MSc',4,'English',50000,'America/New_York')
                    """).params(profile, id).update();
            sql.sql("INSERT INTO tutor_subjects VALUES (?,?)").params(profile, MATH).update();
        }
        return new Account(id, "Bearer " + jwt.generateAccessToken(id, name + "@example.test", name, role));
    }

    private record Account(UUID id, String token) {}
}
