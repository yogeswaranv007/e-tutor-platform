package com.etutor.profile;

import com.etutor.AbstractIntegrationTest;
import com.etutor.auth.security.JwtService;
import com.etutor.user.Role;
import com.etutor.user.User;
import com.etutor.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ProfileIntegrationTest extends AbstractIntegrationTest {
    private static final String STUDENT = "/api/v1/profiles/student/me";
    private static final String TUTOR = "/api/v1/profiles/tutor/me";
    private static final String AVATAR = "/api/v1/profiles/me/avatar";
    private static final String MATH = "10000000-0000-0000-0000-000000000001";
    private static final String STUDENT_BODY = """
            {"fullName":"Dana Student","timezone":"Asia/Kolkata","academicLevel":"Undergraduate",
             "learningInterests":"Algebra","learningPreferences":"Examples first",
             "preferredSubjectIds":["%s"]}
            """.formatted(MATH);
    private static final String TUTOR_BODY = """
            {"fullName":"Taylor Tutor","timezone":"UTC","professionalBio":"I teach algebra through practical examples and guided exercises.",
             "qualifications":"MSc Mathematics","languages":"English, Hindi","areasOfExpertise":"Algebra",
             "yearsExperience":4,"hourlyRatePaise":42575,"subjectIds":["%s"]}
            """.formatted(MATH);

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired JwtService jwt;

    @Test
    void catalogueIsPublicAndRejectsInvalidSubjectSelections() throws Exception {
        mvc.perform(get("/api/v1/subjects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Chemistry"))
                .andExpect(jsonPath("$[4].name").value("Physics"))
                .andExpect(jsonPath("$[5]").doesNotExist());
        var student = session(Role.STUDENT);
        mvc.perform(put(STUDENT).header("Authorization", student).contentType(MediaType.APPLICATION_JSON)
                        .content(STUDENT_BODY.replace(MATH, UUID.randomUUID().toString())))
                .andExpect(status().isBadRequest());
        mvc.perform(put(STUDENT).header("Authorization", student).contentType(MediaType.APPLICATION_JSON)
                        .content(STUDENT_BODY.replace("Asia/Kolkata", "+05:30")))
                .andExpect(status().isBadRequest());
        mvc.perform(get(STUDENT).header("Authorization", student)).andExpect(status().isNotFound());
    }

    @Test
    void studentCreatesUpdatesAndReadsOnlyTheirOwnProfile() throws Exception {
        var student = session(Role.STUDENT);
        var other = session(Role.STUDENT);
        mvc.perform(get(STUDENT).header("Authorization", student)).andExpect(status().isNotFound());
        mvc.perform(put(STUDENT).header("Authorization", student).contentType(MediaType.APPLICATION_JSON).content(STUDENT_BODY))
                .andExpect(status().isOk()).andExpect(jsonPath("$.preferredSubjects[0].id").value(MATH));
        mvc.perform(put(STUDENT).header("Authorization", student).contentType(MediaType.APPLICATION_JSON)
                        .content(STUDENT_BODY.replace("Dana Student", "Dana Updated")))
                .andExpect(status().isOk());
        mvc.perform(get(STUDENT).header("Authorization", student)).andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Dana Updated"))
                .andExpect(jsonPath("$.learningPreferences").value("Examples first"));
        mvc.perform(get(STUDENT).header("Authorization", other)).andExpect(status().isNotFound());
    }

    @Test
    void tutorPersistsProfessionalDetailsAndRejectsMissingExperience() throws Exception {
        var tutor = session(Role.TUTOR);
        mvc.perform(put(TUTOR).header("Authorization", tutor).contentType(MediaType.APPLICATION_JSON)
                        .content(TUTOR_BODY.replace("\"yearsExperience\":4,", "")))
                .andExpect(status().isBadRequest());
        mvc.perform(put(TUTOR).header("Authorization", tutor).contentType(MediaType.APPLICATION_JSON).content(TUTOR_BODY))
                .andExpect(status().isOk());
        mvc.perform(put(TUTOR).header("Authorization", tutor).contentType(MediaType.APPLICATION_JSON)
                        .content(TUTOR_BODY.replace("42575", "45025"))).andExpect(status().isOk());
        mvc.perform(get(TUTOR).header("Authorization", tutor)).andExpect(status().isOk())
                .andExpect(jsonPath("$.hourlyRatePaise").value(45025))
                .andExpect(jsonPath("$.subjects[0].id").value(MATH))
                .andExpect(jsonPath("$.qualifications").value("MSc Mathematics"));
        mvc.perform(get(TUTOR).header("Authorization", session(Role.TUTOR))).andExpect(status().isNotFound());
    }

    @Test
    void rejectsAnonymousCrossRoleAndAdminProfileAccess() throws Exception {
        var student = session(Role.STUDENT);
        var tutor = session(Role.TUTOR);
        var admin = session(Role.ADMIN);
        mvc.perform(get(STUDENT)).andExpect(status().isUnauthorized());
        mvc.perform(put(TUTOR).contentType(MediaType.APPLICATION_JSON).content(TUTOR_BODY))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(TUTOR).header("Authorization", student)).andExpect(status().isForbidden());
        mvc.perform(put(STUDENT).header("Authorization", tutor).contentType(MediaType.APPLICATION_JSON).content(STUDENT_BODY))
                .andExpect(status().isForbidden());
        mvc.perform(get(STUDENT).header("Authorization", admin)).andExpect(status().isForbidden());
        mvc.perform(get(AVATAR).header("Authorization", admin)).andExpect(status().isForbidden());
        mvc.perform(multipart(AVATAR).file(image(10))).andExpect(status().isUnauthorized());
    }

    @Test
    void bothRolesUploadPrivateNormalizedImagesAndInvalidReplacementKeepsOldPhoto() throws Exception {
        var student = session(Role.STUDENT);
        var tutor = session(Role.TUTOR);
        mvc.perform(multipart(AVATAR).file(image(10)).header("Authorization", student)).andExpect(status().isNotFound());
        mvc.perform(put(STUDENT).header("Authorization", student).contentType(MediaType.APPLICATION_JSON).content(STUDENT_BODY))
                .andExpect(status().isOk());
        mvc.perform(put(TUTOR).header("Authorization", tutor).contentType(MediaType.APPLICATION_JSON).content(TUTOR_BODY))
                .andExpect(status().isOk());
        mvc.perform(multipart(AVATAR).file(image(700)).header("Authorization", student)).andExpect(status().isNoContent());
        mvc.perform(get(AVATAR).header("Authorization", tutor)).andExpect(status().isNotFound());
        mvc.perform(multipart(AVATAR).file(image(32)).header("Authorization", tutor)).andExpect(status().isNoContent());
        mvc.perform(multipart(AVATAR).file(new MockMultipartFile("file", "fake.png", "image/png", new byte[]{1, 2}))
                        .header("Authorization", student)).andExpect(status().isBadRequest());
        mvc.perform(multipart(AVATAR).file(image(4097)).header("Authorization", student))
                .andExpect(status().isBadRequest());
        mvc.perform(get(AVATAR)).andExpect(status().isUnauthorized());
        assertThat(photoWidth(student)).isEqualTo(512);
        assertThat(photoWidth(tutor)).isEqualTo(32);
        mvc.perform(get(STUDENT).header("Authorization", student)).andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").value(AVATAR));
    }

    private int photoWidth(String bearer) throws Exception {
        var response = mvc.perform(get(AVATAR).header("Authorization", bearer)).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string("Cache-Control", "no-store")).andReturn().getResponse();
        return ImageIO.read(new ByteArrayInputStream(response.getContentAsByteArray())).getWidth();
    }

    private String session(Role role) {
        String name = UUID.randomUUID().toString();
        var user = users.save(new User(name + "@example.test", name, "unused", role));
        return "Bearer " + jwt.generateAccessToken(user.getId(), user.getEmail(), user.getUsername(), role);
    }

    private static MockMultipartFile image(int width) throws Exception {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, 10, BufferedImage.TYPE_INT_RGB), "png", bytes);
        return new MockMultipartFile("file", "avatar.png", "image/png", bytes.toByteArray());
    }
}
