package com.etutor.availability;

import com.etutor.AbstractIntegrationTest;
import com.etutor.auth.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class PhaseThreeIntegrationTest extends AbstractIntegrationTest {
    private static final String SCHEDULE = "/api/v1/tutor/availability";
    private static final String DIRECTORY = "/api/v1/tutors";
    private static final String SUBJECT = "10000000-0000-0000-0000-000000000001";
    @Autowired MockMvc mvc;
    @Autowired JdbcClient sql;
    @Autowired JwtService jwt;
    @Autowired ObjectMapper json;

    @Test
    void ownsScheduleAndRejectsMalformedOverlapAndStaleUpdates() throws Exception {
        var tutor = user("TUTOR", "First");
        var other = user("TUTOR", "Second");
        var student = user("STUDENT", "Student");
        mvc.perform(get(SCHEDULE)).andExpect(status().isUnauthorized());
        mvc.perform(get(SCHEDULE).header("Authorization", student.token())).andExpect(status().isForbidden());
        mvc.perform(put(SCHEDULE).header("Authorization", student.token()).contentType(MediaType.APPLICATION_JSON)
                .content(body(0, "UTC", "[]", "[]"))).andExpect(status().isForbidden());
        var tomorrow = LocalDate.now(ZoneId.of("UTC")).plusDays(1);
        String windows = "[{\"weekday\":1,\"windows\":[{\"startMinute\":540,\"endMinute\":600},{\"startMinute\":660,\"endMinute\":720}]}]";
        String exceptions = "[{\"date\":\"" + tomorrow + "\",\"windows\":[{\"startMinute\":600,\"endMinute\":660}]}]";
        mvc.perform(put(SCHEDULE).header("Authorization", tutor.token()).contentType(MediaType.APPLICATION_JSON)
                .content(body(0, "UTC", windows.replace("660", "570"), exceptions))).andExpect(status().isBadRequest());
        mvc.perform(put(SCHEDULE).header("Authorization", tutor.token()).contentType(MediaType.APPLICATION_JSON)
                .content(body(0, "Asia/Kolkata", windows, exceptions))).andExpect(status().isConflict());
        mvc.perform(put(SCHEDULE).header("Authorization", tutor.token()).contentType(MediaType.APPLICATION_JSON)
                .content(body(0, "UTC", windows, exceptions.replace(tomorrow.toString(), "2026-02-31"))))
                .andExpect(status().isBadRequest());
        mvc.perform(put(SCHEDULE).header("Authorization", tutor.token()).contentType(MediaType.APPLICATION_JSON)
                .content(body(0, "UTC", windows, exceptions))).andExpect(status().isOk())
                .andExpect(jsonPath("$.weekly[0].windows.length()").value(2));
        mvc.perform(get(SCHEDULE).header("Authorization", tutor.token())).andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(1));
        mvc.perform(get(SCHEDULE).header("Authorization", other.token())).andExpect(status().isOk())
                .andExpect(jsonPath("$.weekly").isEmpty());
        mvc.perform(get(DIRECTORY + "/" + tutor.id() + "/slots").param("from", tomorrow.toString()).param("days", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.slots.length()").value(2));
        mvc.perform(put(SCHEDULE).header("Authorization", tutor.token()).contentType(MediaType.APPLICATION_JSON)
                .content(body(0, "UTC", "[]", "[]"))).andExpect(status().isConflict());
        mvc.perform(put(SCHEDULE).header("Authorization", tutor.token()).contentType(MediaType.APPLICATION_JSON)
                .content(body(1, "UTC", "[]", exceptions.replace("[{\"startMinute\":600,\"endMinute\":660}]", "[]"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.weekly").isEmpty());
        mvc.perform(get(DIRECTORY + "/" + tutor.id() + "/slots").param("from", tomorrow.toString()).param("days", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.slots").isEmpty());
        mvc.perform(get(DIRECTORY + "/" + tutor.id() + "/slots").param("days", "900"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void browsesSearchesFiltersAndPaginatesEnabledTutors() throws Exception {
        var first = user("TUTOR", "Orbits Alpha");
        var second = user("TUTOR", "Orbits Beta");
        var disabled = user("TUTOR", "Orbits Hidden");
        sql.sql("UPDATE users SET enabled = false WHERE id = ?").param(disabled.id()).update();
        sql.sql("UPDATE tutor_profiles SET hourly_rate_paise = 25000, years_experience = 8 WHERE user_id = ?")
                .param(second.id()).update();
        var firstPage = mvc.perform(get(DIRECTORY).param("q", "Orbits").param("limit", "1").param("sort", "PRICE_ASC"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tutors[0].id").value(second.id().toString()))
                .andReturn();
        var cursor = json.readTree(firstPage.getResponse().getContentAsString()).get("nextCursor").asString();
        mvc.perform(get(DIRECTORY).param("q", "Orbits").param("limit", "1").param("sort", "PRICE_ASC").param("cursor", cursor))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tutors[0].id").value(first.id().toString()));
        mvc.perform(get(DIRECTORY).param("q", "differential equations").param("subject", SUBJECT)
                        .param("language", "English").param("maxPrice", "30000").param("minExperience", "8"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tutors.length()").value(1))
                .andExpect(jsonPath("$.tutors[0].subjects[0].name").value("Mathematics"));
        mvc.perform(get(DIRECTORY + "/" + second.id())).andExpect(status().isOk())
                .andExpect(jsonPath("$.qualifications").value("MSc"));
        mvc.perform(get(DIRECTORY + "/" + disabled.id())).andExpect(status().isNotFound());
        mvc.perform(get(DIRECTORY).param("sort", "unknown")).andExpect(status().isBadRequest());
        mvc.perform(get(DIRECTORY).param("cursor", cursor)).andExpect(status().isBadRequest());
        mvc.perform(get(DIRECTORY + "/bad-id")).andExpect(status().isBadRequest());
    }

    private Account user(String role, String name) {
        UUID id = UUID.randomUUID();
        String email = id + "@example.test";
        sql.sql("INSERT INTO users (id,email,username,password_hash,role) VALUES (?,?,?,?,?)")
                .params(id, email, id.toString(), "unused", role).update();
        if (role.equals("TUTOR")) {
            UUID profile = UUID.randomUUID();
            sql.sql("""
                    INSERT INTO tutor_profiles (id,user_id,full_name,professional_bio,qualifications,
                    years_experience,languages,hourly_rate_paise,timezone) VALUES (?,?,?,?,?,?,?,?,?)
                    """).params(profile, id, name, "I teach differential equations", "MSc", 4, "English", 50000, "UTC").update();
            sql.sql("INSERT INTO tutor_subjects VALUES (?,?)").params(profile, UUID.fromString(SUBJECT)).update();
        }
        return new Account(id, "Bearer " + jwt.generateAccessToken(id, email, id.toString(), com.etutor.user.Role.valueOf(role)));
    }

    private static String body(int version, String zone, String weekly, String dates) {
        return """
                {"timezone":"%s","revision":%s,"durationMinutes":30,"bufferMinutes":0,"weekly":%s,"exceptions":%s}
                """.formatted(zone, version, weekly, dates);
    }

    private record Account(UUID id, String token) {}
}
