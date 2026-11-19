package com.lendloop.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lendloop.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The HTTP layer: JWT sign-in, role checks, validation errors and multipart uploads. */
@AutoConfigureMockMvc
class ApiSecurityTest extends IntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtService jwt;

    private String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode node = json.readTree(body);
        assertThat(node.path("user").path("email").asText()).isEqualTo(email);
        return node.path("token").asText();
    }

    @Test
    void protectedEndpointsNeedAValidToken() throws Exception {
        mvc.perform(get("/api/listings")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Please sign in again."));
        mvc.perform(get("/api/listings").header("Authorization", "Bearer not-a-real-token")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/meta")).andExpect(status().isOk()).andExpect(jsonPath("$.categories.length()").value(10));
    }

    @Test
    void wrongPasswordsGetOneGenericMessage() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"aarav@thapar.test\",\"password\":\"wrong\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Incorrect e-mail/roll number or password."));
    }

    @Test
    void onlyAdminsReachTheAdminApi() throws Exception {
        String student = login(AARAV, "Student@123");
        String admin = login(ADMIN, "Admin@123");
        mvc.perform(get("/api/admin/overview").header("Authorization", "Bearer " + student)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/overview").header("Authorization", "Bearer " + admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.students").value(6));
    }

    @Test
    void aSuspendedAccountIsLockedOutEvenWithAnOldToken() throws Exception {
        String token = jwt.issueToken(user("farhan@thapar.test"));
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("suspended")));
    }

    @Test
    void validationErrorsComeBackPerField() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.email").exists())
                .andExpect(jsonPath("$.fields.password").exists());
    }

    @Test
    void listingsAreCreatedWithAMultipartRequest() throws Exception {
        String token = login(AARAV, "Student@123");
        MockMultipartFile listing = new MockMultipartFile("listing", "", MediaType.APPLICATION_JSON_VALUE, """
                {"title":"Casio FX-991EX","description":"Scientific calculator in great shape.","categoryId":1,
                 "condition":"GOOD","type":"SALE","salePrice":1500,"negotiable":true,"pickupLocationId":1}""".getBytes());
        String body = mvc.perform(multipart("/api/listings").file(listing).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long id = json.readTree(body).path("id").asLong();
        mvc.perform(get("/api/listings/" + id).header("Authorization", "Bearer " + login(BELA, "Student@123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.card.price").value(1500.0))
                .andExpect(jsonPath("$.card.owner.verified").value(true));
    }
}
