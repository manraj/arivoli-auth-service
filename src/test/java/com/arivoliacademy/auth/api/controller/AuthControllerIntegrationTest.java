package com.arivoliacademy.auth.api.controller;

import com.arivoliacademy.auth.domain.AuthUserStatus;
import com.arivoliacademy.auth.infrastructure.persistence.entity.AuthUserEntity;
import com.arivoliacademy.auth.infrastructure.persistence.repository.AuthUserRepository;
import com.arivoliacademy.auth.infrastructure.persistence.repository.RefreshTokenRepository;
import com.arivoliacademy.auth.application.TokenService;
import com.arivoliacademy.auth.support.AuthTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuthUserRepository authUserRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private TokenService tokenService;

    private AuthTestSupport authTestSupport;

    @BeforeEach
    void setUp() {
        authTestSupport = new AuthTestSupport(mockMvc, objectMapper);
    }

    @Test
    void signupSuccess() throws Exception {
        JsonNode data = authTestSupport.signup("demo.user", "demo@example.com");

        assertThat(data.path("accessToken").asText()).isNotBlank();
        assertThat(data.path("refreshToken").asText()).isNotBlank();
        assertThat(data.path("user").path("roles").toString()).contains("USER");
    }

    @Test
    void duplicateEmailBlocked() throws Exception {
        authTestSupport.signup("user.one", "same@example.com");

        mockMvc.perform(post("/v1/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "user.two",
                                  "email": "same@example.com",
                                  "password": "Password123!",
                                  "displayName": "User Two"
                                }
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void duplicateUsernameBlocked() throws Exception {
        authTestSupport.signup("same.user", "one@example.com");

        mockMvc.perform(post("/v1/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "same.user",
                                  "email": "two@example.com",
                                  "password": "Password123!",
                                  "displayName": "User Two"
                                }
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void signinSuccess() throws Exception {
        authTestSupport.signup("signin.user", "signin@example.com");
        JsonNode data = authTestSupport.signin("signin@example.com", "Password123!");

        assertThat(data.path("accessToken").asText()).isNotBlank();
    }

    @Test
    void signinInvalidPassword() throws Exception {
        authTestSupport.signup("invalid.pass", "invalid@example.com");

        mockMvc.perform(post("/v1/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "usernameOrEmail": "invalid@example.com",
                                  "password": "WrongPassword!"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void inactiveUserBlocked() throws Exception {
        authTestSupport.signup("inactive.user", "inactive@example.com");
        AuthUserEntity user = authUserRepository.findByUsername("inactive.user").orElseThrow();
        user.setStatus(AuthUserStatus.INACTIVE);
        authUserRepository.save(user);

        mockMvc.perform(post("/v1/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "usernameOrEmail": "inactive@example.com",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshTokenSuccess() throws Exception {
        JsonNode signup = authTestSupport.signup("refresh.user", "refresh@example.com");
        String refreshToken = signup.path("refreshToken").asText();

        mockMvc.perform(post("/v1/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(refreshToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());
    }

    @Test
    void expiredRefreshTokenBlocked() throws Exception {
        JsonNode signup = authTestSupport.signup("expired.user", "expired@example.com");
        String refreshToken = signup.path("refreshToken").asText();

        refreshTokenRepository.findByTokenHash(tokenService.hashToken(refreshToken)).ifPresent(token -> {
            token.setExpiresAt(java.time.Instant.now().minusSeconds(60));
            refreshTokenRepository.save(token);
        });

        mockMvc.perform(post("/v1/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(refreshToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void revokedRefreshTokenBlocked() throws Exception {
        JsonNode signup = authTestSupport.signup("revoke.user", "revoke@example.com");
        String refreshToken = signup.path("refreshToken").asText();

        mockMvc.perform(post("/v1/logout")
                        .header("Authorization", "Bearer " + signup.path("accessToken").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(refreshToken)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/v1/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(refreshToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void setupRequiredTrueWhenNoUsers() throws Exception {
        JsonNode data = authTestSupport.setupRequired();
        assertThat(data.path("setupRequired").asBoolean()).isTrue();
    }

    @Test
    void setupRequiredFalseAfterFirstUser() throws Exception {
        authTestSupport.signup("existing.user", "existing@example.com");
        JsonNode data = authTestSupport.setupRequired();
        assertThat(data.path("setupRequired").asBoolean()).isFalse();
    }

    @Test
    void setupSuperAdminSuccessWhenNoUsers() throws Exception {
        JsonNode data = authTestSupport.setupSuperAdmin("super.admin", "super@example.com");
        assertThat(data.path("accessToken").asText()).isNotBlank();
        assertThat(data.path("user").path("roles").toString()).contains("SUPER_ADMIN");
    }

    @Test
    void setupSuperAdminBlockedWhenUserExists() throws Exception {
        authTestSupport.signup("blocks.admin", "blocks@example.com");

        mockMvc.perform(post("/v1/setup-superadmin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "super.admin",
                                  "email": "super@example.com",
                                  "password": "Password123!",
                                  "displayName": "Super Admin"
                                }
                                """))
                .andExpect(status().isConflict());
    }
}
