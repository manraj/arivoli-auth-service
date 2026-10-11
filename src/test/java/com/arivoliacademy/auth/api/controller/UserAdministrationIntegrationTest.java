package com.arivoliacademy.auth.api.controller;

import com.arivoliacademy.auth.application.RolePermissionService;
import com.arivoliacademy.auth.infrastructure.persistence.repository.AuthUserRepository;
import com.arivoliacademy.auth.support.AuthTestSupport;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** D-9: admins create accounts with a temporary password the user must replace, and activate / deactivate them. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UserAdministrationIntegrationTest {

    private static final String PASSWORD = "Password123!";
    private static final String TEMPORARY_PASSWORD = "Temporary123!";
    private static final String NEW_PASSWORD = "Chosen456!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuthUserRepository authUserRepository;

    @Autowired
    private RolePermissionService rolePermissionService;

    private AuthTestSupport authTestSupport;
    private String tenantAdminId;

    @BeforeEach
    void setUp() throws Exception {
        authTestSupport = new AuthTestSupport(mockMvc, objectMapper);
        tenantAdminId = signupUser("admin.tenant");
        rolePermissionService.assignRole(tenantAdminId, PlatformRoles.TENANT_ADMIN, "tenant-a", null, null, null);
        String storeAdminId = signupUser("admin.store");
        rolePermissionService.assignRole(storeAdminId, PlatformRoles.ORG_UNIT_ADMIN, "tenant-a", "org-a", "unit-s", null);
    }

    @Test
    void createdUserMustReplaceTheTemporaryPasswordBeforeSigningIn() throws Exception {
        JsonNode created = createUser(signin("admin.tenant", PASSWORD), "new.staff",
                PlatformRoles.STAFF, "tenant-a", "org-a", "unit-s", status().isCreated());
        assertThat(created.path("status").asText()).isEqualTo("ACTIVE");
        assertThat(created.path("assignments").toString()).contains(PlatformRoles.STAFF).contains("unit-s");

        MvcResult refused = signinRequest("new.staff", TEMPORARY_PASSWORD, status().isForbidden());
        assertThat(errorCode(refused)).isEqualTo("PASSWORD_CHANGE_REQUIRED");
        signinRequest("new.staff", "WrongPassword1!", status().isUnauthorized());

        changePassword("new.staff", TEMPORARY_PASSWORD, TEMPORARY_PASSWORD, status().isBadRequest());
        changePassword("new.staff", "WrongPassword1!", NEW_PASSWORD, status().isUnauthorized());
        JsonNode changed = changePassword("new.staff", TEMPORARY_PASSWORD, NEW_PASSWORD, status().isOk());
        assertThat(changed.path("accessToken").asText()).isNotBlank();
        assertThat(changed.path("user").path("organizationUnitId").asText()).isEqualTo("unit-s");

        signinRequest("new.staff", TEMPORARY_PASSWORD, status().isUnauthorized());
        assertThat(signin("new.staff", NEW_PASSWORD)).isNotBlank();
    }

    @Test
    void createRespectsTheCallersLevelAndUniqueness() throws Exception {
        String storeToken = signin("admin.store", PASSWORD);

        createUser(storeToken, "outside", PlatformRoles.STAFF, "tenant-a", "org-a", "unit-other", status().isForbidden());
        createUser(storeToken, "manager", PlatformRoles.ORG_MANAGER, "tenant-a", "org-a", null, status().isForbidden());
        createUser(storeToken, "store.staff", PlatformRoles.STAFF, "tenant-a", "org-a", "unit-s", status().isCreated());
        createUser(storeToken, "store.staff", PlatformRoles.STAFF, "tenant-a", "org-a", "unit-s", status().isConflict());
        assertThat(authUserRepository.findByUsername("outside")).isEmpty();
    }

    @Test
    void deactivatedUserCannotSignInUntilReactivated() throws Exception {
        String tenantToken = signin("admin.tenant", PASSWORD);
        String staffId = createUser(tenantToken, "leaving.staff", PlatformRoles.STAFF, "tenant-a", "org-a", "unit-s",
                status().isCreated()).path("id").asText();
        changePassword("leaving.staff", TEMPORARY_PASSWORD, NEW_PASSWORD, status().isOk());

        assertThat(updateStatus(tenantToken, staffId, "INACTIVE", status().isOk()).path("status").asText())
                .isEqualTo("INACTIVE");
        signinRequest("leaving.staff", NEW_PASSWORD, status().isUnauthorized());

        updateStatus(tenantToken, staffId, "ACTIVE", status().isOk());
        assertThat(signin("leaving.staff", NEW_PASSWORD)).isNotBlank();
    }

    @Test
    void statusChangesNeedAuthorityOverEveryRoleTheUserHolds() throws Exception {
        String storeToken = signin("admin.store", PASSWORD);
        String customerId = signupUser("plain.customer");

        updateStatus(storeToken, tenantAdminId, "INACTIVE", status().isNotFound());
        updateStatus(storeToken, customerId, "INACTIVE", status().isNotFound());
        updateStatus(signin("admin.tenant", PASSWORD), tenantAdminId, "INACTIVE", status().isForbidden());
        updateStatus(storeToken, customerId, "LOCKED", status().isBadRequest());

        String staffId = createUser(storeToken, "store.helper", PlatformRoles.STAFF, "tenant-a", "org-a", "unit-s",
                status().isCreated()).path("id").asText();
        rolePermissionService.assignRole(staffId, PlatformRoles.ORG_MANAGER, "tenant-a", "org-a", null, null);
        updateStatus(storeToken, staffId, "INACTIVE", status().isForbidden());
    }

    private JsonNode createUser(
            String token,
            String username,
            String roleCode,
            String tenantId,
            String organizationId,
            String unitId,
            ResultMatcher expected
    ) throws Exception {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("username", username);
        body.put("email", username + "@example.com");
        body.put("displayName", "User " + username);
        body.put("temporaryPassword", TEMPORARY_PASSWORD);
        body.put("roleCode", roleCode);
        body.put("tenantId", tenantId);
        body.put("organizationId", organizationId);
        body.put("organizationUnitId", unitId);
        return data(mockMvc.perform(post("/v1/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(expected)
                .andReturn());
    }

    private JsonNode updateStatus(String token, String userId, String status, ResultMatcher expected) throws Exception {
        return data(mockMvc.perform(patch("/v1/users/{userId}/status", userId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", status))))
                .andExpect(expected)
                .andReturn());
    }

    private JsonNode changePassword(String username, String current, String next, ResultMatcher expected)
            throws Exception {
        return data(mockMvc.perform(post("/v1/password/change")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "usernameOrEmail", username,
                                "currentPassword", current,
                                "newPassword", next))))
                .andExpect(expected)
                .andReturn());
    }

    private MvcResult signinRequest(String username, String password, ResultMatcher expected) throws Exception {
        return mockMvc.perform(post("/v1/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "usernameOrEmail", username,
                                "password", password))))
                .andExpect(expected)
                .andReturn();
    }

    private String signin(String username, String password) throws Exception {
        return data(signinRequest(username, password, status().isOk())).path("accessToken").asText();
    }

    private String errorCode(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("code").asText();
    }

    private JsonNode data(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString();
        return body.isEmpty() ? objectMapper.missingNode() : objectMapper.readTree(body).path("data");
    }

    private String signupUser(String username) throws Exception {
        authTestSupport.signup(username, username + "@example.com");
        return authUserRepository.findByUsername(username).orElseThrow().getId();
    }
}
