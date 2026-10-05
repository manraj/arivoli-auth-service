package com.arivoliacademy.auth.api.controller;

import com.arivoliacademy.auth.application.PasswordService;
import com.arivoliacademy.auth.application.RolePermissionService;
import com.arivoliacademy.auth.domain.AuthUserStatus;
import com.arivoliacademy.auth.domain.UserIdGenerator;
import com.arivoliacademy.auth.infrastructure.persistence.entity.AuthUserEntity;
import com.arivoliacademy.auth.infrastructure.persistence.repository.AuthUserRepository;
import com.arivoliacademy.auth.support.AuthTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UserIdIntegrationTest {

    private static final String LEGACY_ID = "3f2a9c1e-7b4d-4e8a-9c2f-1a2b3c4d5e6f";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuthUserRepository authUserRepository;

    @Autowired
    private PasswordService passwordService;

    @Autowired
    private RolePermissionService rolePermissionService;

    private AuthTestSupport authTestSupport;

    @BeforeEach
    void setUp() {
        authTestSupport = new AuthTestSupport(mockMvc, objectMapper);
    }

    @Test
    void newUserGetsShortIdInResponseTokenAndDatabase() throws Exception {
        JsonNode signup = authTestSupport.signup("short.id", "short.id@example.com");

        String userId = signup.path("user").path("userId").asText();
        assertThat(UserIdGenerator.isValid(userId)).isTrue();
        assertThat(authUserRepository.findByUsername("short.id").orElseThrow().getId()).isEqualTo(userId);

        mockMvc.perform(get("/v1/me").header("Authorization", "Bearer " + signup.path("accessToken").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(userId));
    }

    @Test
    void existingUuidUserStillSignsIn() throws Exception {
        authUserRepository.saveAndFlush(AuthUserEntity.builder()
                .id(LEGACY_ID)
                .username("legacy.user")
                .email("legacy@example.com")
                .passwordHash(passwordService.hashPassword("Password123!"))
                .displayName("Legacy User")
                .status(AuthUserStatus.ACTIVE)
                .firstLogin(false)
                .build());
        rolePermissionService.assignDefaultUserRole(LEGACY_ID);

        JsonNode signin = authTestSupport.signin("legacy@example.com", "Password123!");

        assertThat(signin.path("user").path("userId").asText()).isEqualTo(LEGACY_ID);
        assertThat(signin.path("user").path("roles").toString()).contains("USER");
        mockMvc.perform(get("/v1/me").header("Authorization", "Bearer " + signin.path("accessToken").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(LEGACY_ID));
    }

    @Test
    void roleAssignmentsAcceptShortIdsInThePath() throws Exception {
        String adminToken = authTestSupport.setupSuperAdmin("id.admin", "id.admin@example.com")
                .path("accessToken").asText();
        String userId = authTestSupport.signup("assigned.user", "assigned@example.com")
                .path("user").path("userId").asText();

        mockMvc.perform(get("/v1/users/{userId}/role-assignments", userId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].userId").value(userId))
                .andExpect(jsonPath("$.data[0].roleCode").value("USER"));
    }
}
