package com.example.petservice.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(properties = {
    "app.auth.require-email-verification=true",
    "app.security.login-rate-limit.max-attempts=5",
    "app.security.login-rate-limit.window-minutes=15"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class AuthFlowIntegrationTest {
  @Container
  static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  @MockBean
  private AuthMailService mailService;

  @DynamicPropertySource
  static void postgresProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", postgres::getJdbcUrl);
    registry.add("spring.datasource.username", postgres::getUsername);
    registry.add("spring.datasource.password", postgres::getPassword);
    registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    registry.add("spring.flyway.enabled", () -> "true");
  }

  @Test
  void emailVerificationRefreshRotationAndLogoutRevokeSessions() throws Exception {
    String email = uniqueEmail("verify");
    String password = "Password123!";

    mockMvc.perform(post("/api/auth/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content(registerBody("Verify User", email, password)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").doesNotExist())
        .andExpect(jsonPath("$.user.emailVerified").value(false));

    ArgumentCaptor<String> verificationToken = ArgumentCaptor.forClass(String.class);
    verify(mailService).sendVerificationEmail(eq(email), verificationToken.capture());

    mockMvc.perform(post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(loginBody(email, password)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));

    mockMvc.perform(post("/api/auth/verify-email")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"token": "%s"}
                """.formatted(verificationToken.getValue())))
        .andExpect(status().isOk());

    JsonNode firstSession = login(email, password);
    String accessToken = firstSession.get("token").asText();
    String refreshToken = firstSession.get("refreshToken").asText();

    mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + accessToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.emailVerified").value(true));

    JsonNode rotatedSession = json(mockMvc.perform(post("/api/auth/refresh")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"refreshToken": "%s"}
                """.formatted(refreshToken)))
        .andExpect(status().isOk())
        .andReturn());
    String rotatedAccess = rotatedSession.get("token").asText();
    String rotatedRefresh = rotatedSession.get("refreshToken").asText();

    mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + accessToken))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + rotatedAccess))
        .andExpect(status().isOk());

    mockMvc.perform(post("/api/auth/refresh")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"refreshToken": "%s"}
                """.formatted(refreshToken)))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + rotatedAccess))
        .andExpect(status().isUnauthorized());

    JsonNode secondSession = login(email, password);
    String secondAccess = secondSession.get("token").asText();
    String secondRefresh = secondSession.get("refreshToken").asText();
    mockMvc.perform(post("/api/auth/logout")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"refreshToken": "%s"}
                """.formatted(secondRefresh)))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + secondAccess))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void passwordResetChangesPasswordAndRevokesExistingSessions() throws Exception {
    String email = uniqueEmail("reset");
    String oldPassword = "Password123!";
    String newPassword = "NewPassword456!";
    registerAndVerify(email, oldPassword);

    JsonNode session = login(email, oldPassword);
    String refreshToken = session.get("refreshToken").asText();

    mockMvc.perform(post("/api/auth/forgot-password")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"email": "%s"}
                """.formatted(email)))
        .andExpect(status().isOk());

    ArgumentCaptor<String> resetToken = ArgumentCaptor.forClass(String.class);
    verify(mailService).sendPasswordResetEmail(eq(email), resetToken.capture());

    mockMvc.perform(post("/api/auth/reset-password")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"token": "%s", "password": "%s"}
                """.formatted(resetToken.getValue(), newPassword)))
        .andExpect(status().isOk());

    mockMvc.perform(post("/api/auth/refresh")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"refreshToken": "%s"}
                """.formatted(refreshToken)))
        .andExpect(status().isUnauthorized());

    mockMvc.perform(post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(loginBody(email, oldPassword)))
        .andExpect(status().isUnauthorized());

    mockMvc.perform(post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(loginBody(email, newPassword)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").isNotEmpty())
        .andExpect(jsonPath("$.refreshToken").isNotEmpty());
  }

  @Test
  void loginIsRateLimitedAfterRepeatedFailures() throws Exception {
    String email = uniqueEmail("ratelimit");
    String ip = "203.0.113." + (10 + Math.abs(email.hashCode() % 200));

    for (int attempt = 0; attempt < 5; attempt++) {
      mockMvc.perform(post("/api/auth/login")
              .header("X-Real-IP", ip)
              .contentType(MediaType.APPLICATION_JSON)
              .content(loginBody(email, "WrongPassword!")))
          .andExpect(status().isUnauthorized());
    }

    mockMvc.perform(post("/api/auth/login")
            .header("X-Real-IP", ip)
            .contentType(MediaType.APPLICATION_JSON)
            .content(loginBody(email, "WrongPassword!")))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
  }

  private void registerAndVerify(String email, String password) throws Exception {
    mockMvc.perform(post("/api/auth/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content(registerBody("Reset User", email, password)))
        .andExpect(status().isOk());
    ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
    verify(mailService).sendVerificationEmail(eq(email), token.capture());
    mockMvc.perform(post("/api/auth/verify-email")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"token": "%s"}
                """.formatted(token.getValue())))
        .andExpect(status().isOk());
  }

  private JsonNode login(String email, String password) throws Exception {
    MvcResult result = mockMvc.perform(post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(loginBody(email, password)))
        .andExpect(status().isOk())
        .andReturn();
    return json(result);
  }

  private JsonNode json(MvcResult result) throws Exception {
    return objectMapper.readTree(result.getResponse().getContentAsString());
  }

  private String uniqueEmail(String prefix) {
    return prefix + "-" + UUID.randomUUID() + "@example.com";
  }

  private String registerBody(String fullName, String email, String password) {
    return """
        {"fullName": "%s", "email": "%s", "password": "%s"}
        """.formatted(fullName, email, password);
  }

  private String loginBody(String email, String password) {
    return """
        {"email": "%s", "password": "%s"}
        """.formatted(email, password);
  }
}
