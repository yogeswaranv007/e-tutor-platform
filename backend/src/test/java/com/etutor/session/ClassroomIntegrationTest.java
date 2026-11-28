package com.etutor.session;

import com.etutor.AbstractIntegrationTest;
import com.etutor.auth.security.JwtService;
import com.etutor.user.Role;
import io.jsonwebtoken.Jwts;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ClassroomIntegrationTest extends AbstractIntegrationTest {
    private static final String APP_ID = "vpaas-magic-cookie-classroom-test";
    private static final String KEY_ID = APP_ID + "/test";
    private static final KeyPair KEY = keyPair();

    @Autowired MockMvc mvc;
    @Autowired JdbcClient sql;
    @Autowired JwtService jwt;
    @Autowired ObjectMapper json;
    @Autowired EntityManager entities;

    @DynamicPropertySource
    static void videoProperties(DynamicPropertyRegistry registry) {
        registry.add("app.jaas.app-id", () -> APP_ID);
        registry.add("app.jaas.key-id", () -> KEY_ID);
        registry.add("app.jaas.private-key-base64", () -> Base64.getEncoder().encodeToString(KEY.getPrivate().getEncoded()));
    }

    @Test
    void onlyBookedParticipantsReceiveShortLivedRoomSpecificSignedTokens() throws Exception {
        var student = account(Role.STUDENT);
        var tutor = account(Role.TUTOR);
        var other = account(Role.TUTOR);
        var admin = account(Role.ADMIN);
        Instant now = Instant.now();
        UUID id = booking(student, tutor, "CONFIRMED", now.minusSeconds(60));
        mvc.perform(post(path(id, "join"))).andExpect(status().isUnauthorized());
        join(other, id).andExpect(status().isNotFound());
        join(admin, id).andExpect(status().isForbidden());
        assertToken(student, id, false, now);
        assertToken(tutor, id, true, now);
        sql.sql("UPDATE users SET enabled=false WHERE id=?").param(student.id()).update();
        entities.clear();
        join(student, id).andExpect(status().isForbidden());
    }

    @Test
    void joinRejectsUnpaidEarlyExpiredAndEndedBookings() throws Exception {
        var student = account(Role.STUDENT);
        var tutor = account(Role.TUTOR);
        Instant now = Instant.now();
        UUID ended = booking(student, tutor, "CONFIRMED", now.minusSeconds(3600));
        UUID expired = booking(student, tutor, "EXPIRED", now.minusSeconds(120));
        UUID unpaid = booking(student, tutor, "PENDING_PAYMENT", now.plusSeconds(7200));
        UUID early = booking(student, tutor, "CONFIRMED", now.plusSeconds(3600));
        join(student, ended).andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("The scheduled classroom time has ended."));
        join(student, expired).andExpect(status().isConflict());
        join(student, unpaid).andExpect(status().isConflict());
        join(tutor, early).andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("The classroom opens at the scheduled start time."));
    }

    @Test
    void dashboardShowsOnlyOwnedBookingsAndNetCollectionsAfterIdempotentTutorCompletion() throws Exception {
        var student = account(Role.STUDENT);
        var tutor = account(Role.TUTOR);
        var other = account(Role.TUTOR);
        var outsider = account(Role.STUDENT);
        Instant now = Instant.now();
        UUID old = booking(student, tutor, "CONFIRMED", now.minusSeconds(3600));
        UUID current = booking(student, tutor, "CONFIRMED", now.minusSeconds(60));
        booking(outsider, other, "CONFIRMED", now.plusSeconds(900));
        UUID order = UUID.randomUUID();
        UUID payment = UUID.randomUUID();
        sql.sql("INSERT INTO payment_orders(id, booking_id, amount_paise) VALUES (?, ?, 2000)")
                .params(order.toString(), old).update();
        sql.sql("""
                INSERT INTO payment_attempts(id,order_id,amount_paise,status,applied) VALUES (?,?,2000,'CAPTURED',true)
                """).params(payment.toString(),order.toString()).update();
        sql.sql("""
                INSERT INTO payment_refunds(id,payment_id,amount_paise,reason,status)
                VALUES (?,?,500,'Classroom test','PROCESSED')
                """).params(UUID.randomUUID(), payment.toString()).update();
        mvc.perform(get("/api/v1/dashboard/student")).andExpect(status().isUnauthorized());
        dashboard(tutor, "student").andExpect(status().isForbidden());
        dashboard(student, "tutor").andExpect(status().isForbidden());
        dashboard(student, "student").andExpect(status().isOk())
                .andExpect(jsonPath("$.scheduled.length()").value(1)).andExpect(jsonPath("$.scheduled[0].id").value(current.toString()))
                .andExpect(jsonPath("$.recent[0].id").value(old.toString()));
        dashboard(tutor, "tutor").andExpect(status().isOk()).andExpect(jsonPath("$.completedNetPaise").value(0))
                .andExpect(jsonPath("$.schedule.scheduled.length()").value(1));
        complete(student, old).andExpect(status().isForbidden());
        complete(other, old).andExpect(status().isNotFound());
        complete(tutor, current).andExpect(status().isConflict());
        String first = complete(tutor, old).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andReturn().getResponse().getContentAsString();
        String timestamp = json.readTree(first).get("completedAt").asText();
        complete(tutor, old).andExpect(status().isOk()).andExpect(jsonPath("$.completedAt").value(timestamp));
        join(tutor, old).andExpect(status().isConflict());
        dashboard(tutor, "tutor").andExpect(status().isOk()).andExpect(jsonPath("$.completedNetPaise").value(1500))
                .andExpect(jsonPath("$.schedule.recent[0].status").value("COMPLETED"));
    }

    @Test
    void invalidVideoConfigurationFailsClosed() {
        var provider = new JaasVideoProvider(APP_ID, KEY_ID, "");
        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                provider.access(UUID.randomUUID(), UUID.randomUUID(), "Test", false, Instant.now(), Instant.now().plusSeconds(120)))
                .isInstanceOf(com.etutor.common.exception.ApiException.class)
                .hasMessage("Video classrooms are unavailable. Please try again later.");
    }

    private void assertToken(Account actor, UUID booking, boolean moderator, Instant now) throws Exception {
        var response = join(actor, booking).andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.roomName").value(APP_ID + "/etutor-" + booking))
                .andReturn().getResponse();
        var access = json.readTree(response.getContentAsString());
        var token = Jwts.parser().verifyWith(KEY.getPublic()).requireIssuer("chat").requireSubject(APP_ID)
                .requireAudience("jitsi").build().parseSignedClaims(access.get("jwt").asText());
        assertThat(token.getHeader().getKeyId()).isEqualTo(KEY_ID);
        assertThat(token.getHeader().getAlgorithm()).isEqualTo("RS256");
        assertThat(token.getPayload().get("room")).isEqualTo("etutor-" + booking);
        assertThat(token.getPayload().getExpiration().toInstant()).isAfter(now).isBeforeOrEqualTo(now.plusSeconds(305));
        var context = (Map<?, ?>) token.getPayload().get("context");
        var user = (Map<?, ?>) context.get("user");
        assertThat(user.get("id")).isEqualTo(actor.id().toString());
        assertThat(user.get("moderator")).isEqualTo(Boolean.toString(moderator));
        assertThat(user.get("email")).isNull();
    }

    private ResultActions join(Account actor, UUID id) throws Exception {
        return mvc.perform(post(path(id, "join")).header("Authorization", actor.token()));
    }

    private ResultActions complete(Account actor, UUID id) throws Exception {
        return mvc.perform(post(path(id, "complete")).header("Authorization", actor.token()));
    }

    private ResultActions dashboard(Account actor, String role) throws Exception {
        return mvc.perform(get("/api/v1/dashboard/" + role).header("Authorization", actor.token()));
    }

    private static String path(UUID id, String action) { return "/api/v1/sessions/" + id + "/" + action; }

    private Account account(Role role) {
        UUID id = UUID.randomUUID();
        String username = "classroom-" + id;
        String email = username + "@example.test";
        sql.sql("INSERT INTO users(id,email,username,password_hash,role) VALUES (?,?,?,'unused',?)")
                .params(id, email, username, role.name()).update();
        return new Account(id, "Bearer " + jwt.generateAccessToken(id, email, username, role));
    }

    private UUID booking(Account student, Account tutor, String state, Instant start) {
        UUID id = UUID.randomUUID();
        var begin = start.atOffset(ZoneOffset.UTC);
        var end = begin.plusMinutes(30);
        sql.sql("""
                INSERT INTO bookings(id,student_id,tutor_id,subject_id,student_name,tutor_name,subject_name,timezone,
                    starts_at,ends_at,occupied_until,duration_minutes,price_paise,created_at,expires_at,status,idempotency_key,confirmed_at)
                VALUES (?,?,?,'10000000-0000-0000-0000-000000000001','Test Student','Test Tutor','Mathematics','UTC',
                    ?,?,?,30,2000,?,?,?,gen_random_uuid(),CASE WHEN ?='CONFIRMED' THEN CAST(? AS TIMESTAMPTZ) END)
                """).params(id,student.id(),tutor.id(),begin,end,end,begin.minusHours(2),
                state.equals("PENDING_PAYMENT") ? begin.minusMinutes(1) : begin.minusHours(1),
                state,state,begin.minusHours(2)).update();
        return id;
    }

    private static KeyPair keyPair() {
        try {
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private record Account(UUID id, String token) {}
}
