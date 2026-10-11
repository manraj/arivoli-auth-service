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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** D-9: admins grant and revoke roles only inside their active level, each role at its own level. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RoleGrantIntegrationTest {

    private static final String PASSWORD = "Password123!";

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
    private String customerId;

    @BeforeEach
    void setUp() throws Exception {
        authTestSupport = new AuthTestSupport(mockMvc, objectMapper);
        tenantAdminId = createUser("grant.tenant");
        rolePermissionService.assignRole(tenantAdminId, PlatformRoles.TENANT_ADMIN, "tenant-a", null, null, null);
        String storeAdminId = createUser("grant.store");
        rolePermissionService.assignRole(storeAdminId, PlatformRoles.ORG_UNIT_ADMIN, "tenant-a", "org-a", "unit-s", null);
        customerId = createUser("grant.customer");
    }

    @Test
    void grantableRolesDependOnTheCallersRoleAndLevel() throws Exception {
        assertThat(grantableRoles(signin("grant.tenant"))).containsExactly(
                PlatformRoles.TENANT_ADMIN, PlatformRoles.ORG_ADMIN, PlatformRoles.ORG_MANAGER,
                PlatformRoles.ORG_UNIT_ADMIN, PlatformRoles.ECOM_ADMIN, PlatformRoles.ECOM_MANAGER, PlatformRoles.STAFF);
        assertThat(grantableRoles(signin("grant.store"))).containsExactly(
                PlatformRoles.ECOM_ADMIN, PlatformRoles.ECOM_MANAGER, PlatformRoles.STAFF);
        assertThat(grantableRoles(signin("grant.customer"))).isEmpty();
    }

    @Test
    void tenantAdminMakesACustomerStoreAdminWhoThenLandsInTheStore() throws Exception {
        String tenantToken = signin("grant.tenant");

        JsonNode found = data(mockMvc.perform(get("/v1/users/lookup")
                        .param("identifier", "GRANT.CUSTOMER@example.com")
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(found.path("id").asText()).isEqualTo(customerId);
        assertThat(found.path("assignments")).isEmpty();

        assign(tenantToken, customerId, PlatformRoles.ORG_UNIT_ADMIN, "tenant-a", "org-a", "unit-s", status().isCreated());

        JsonNode me = data(mockMvc.perform(get("/v1/me").header("Authorization", "Bearer " + signin("grant.customer")))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(me.path("scopeLevel").asText()).isEqualTo("ORGANIZATION_UNIT");
        assertThat(me.path("organizationUnitId").asText()).isEqualTo("unit-s");
        assertThat(me.path("roles").toString()).contains(PlatformRoles.ORG_UNIT_ADMIN);
    }

    @Test
    void grantsMustStayInsideTheCallersLevelAndMatchTheRoleLevel() throws Exception {
        String tenantToken = signin("grant.tenant");

        assign(tenantToken, customerId, PlatformRoles.STAFF, "tenant-b", "org-b", "unit-b", status().isForbidden());
        assign(tenantToken, customerId, PlatformRoles.SUPER_ADMIN, null, null, null, status().isForbidden());
        assign(tenantToken, customerId, PlatformRoles.ORG_MANAGER, "tenant-a", "org-a", "unit-s", status().isBadRequest());
        assign(tenantToken, customerId, PlatformRoles.ORG_UNIT_ADMIN, "tenant-a", "org-a", null, status().isBadRequest());
    }

    @Test
    void storeAdminGrantsOnlyStoreRolesInTheirStore() throws Exception {
        String storeToken = signin("grant.store");

        assign(storeToken, customerId, PlatformRoles.ORG_MANAGER, "tenant-a", "org-a", null, status().isForbidden());
        assign(storeToken, customerId, PlatformRoles.ORG_UNIT_ADMIN, "tenant-a", "org-a", "unit-s", status().isForbidden());
        assign(storeToken, customerId, PlatformRoles.STAFF, "tenant-a", "org-a", "unit-other", status().isForbidden());
        assign(storeToken, customerId, PlatformRoles.STAFF, "tenant-a", "org-a", "unit-s", status().isCreated());
    }

    @Test
    void revokedAccessCanBeGrantedAgain() throws Exception {
        String tenantToken = signin("grant.tenant");
        long assignmentId = assign(tenantToken, customerId, PlatformRoles.STAFF, "tenant-a", "org-a", "unit-s",
                status().isCreated()).path("id").asLong();

        mockMvc.perform(delete("/v1/users/{userId}/role-assignments/{assignmentId}", customerId, assignmentId)
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk());
        JsonNode regranted = assign(tenantToken, customerId, PlatformRoles.STAFF, "tenant-a", "org-a", "unit-s",
                status().isCreated());

        assertThat(regranted.path("id").asLong()).isEqualTo(assignmentId);
        assertThat(regranted.path("active").asBoolean()).isTrue();
        assign(tenantToken, customerId, PlatformRoles.STAFF, "tenant-a", "org-a", "unit-s", status().isConflict());
    }

    @Test
    void adminsCannotChangeTheirOwnAccess() throws Exception {
        String tenantToken = signin("grant.tenant");
        long ownAssignmentId = rolePermissionService.resolveAuthorizationContext(tenantAdminId).assignments().stream()
                .filter(view -> PlatformRoles.TENANT_ADMIN.equals(view.roleCode()))
                .findFirst().orElseThrow().assignmentId();

        mockMvc.perform(delete("/v1/users/{userId}/role-assignments/{assignmentId}", tenantAdminId, ownAssignmentId)
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden());
        assign(tenantToken, tenantAdminId, PlatformRoles.ORG_ADMIN, "tenant-a", "org-a", null, status().isForbidden());
    }

    @Test
    void lookupNeedsAnExactMatchAndRoleAssignPermission() throws Exception {
        mockMvc.perform(get("/v1/users/lookup").param("identifier", "grant")
                        .header("Authorization", "Bearer " + signin("grant.tenant")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/v1/users/lookup").param("identifier", "grant.tenant")
                        .header("Authorization", "Bearer " + signin("grant.customer")))
                .andExpect(status().isForbidden());
    }

    private JsonNode assign(
            String token,
            String userId,
            String roleCode,
            String tenantId,
            String organizationId,
            String unitId,
            ResultMatcher expected
    ) throws Exception {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("roleCode", roleCode);
        body.put("tenantId", tenantId);
        body.put("organizationId", organizationId);
        body.put("organizationUnitId", unitId);
        return data(mockMvc.perform(post("/v1/users/{userId}/role-assignments", userId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(expected)
                .andReturn());
    }

    private List<String> grantableRoles(String token) throws Exception {
        JsonNode roles = data(mockMvc.perform(get("/v1/me/grantable-roles").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn());
        List<String> codes = new ArrayList<>();
        roles.forEach(role -> codes.add(role.path("roleCode").asText()));
        return codes;
    }

    private JsonNode data(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString();
        return body.isEmpty() ? objectMapper.missingNode() : objectMapper.readTree(body).path("data");
    }

    private String createUser(String username) throws Exception {
        authTestSupport.signup(username, username + "@example.com");
        return authUserRepository.findByUsername(username).orElseThrow().getId();
    }

    private String signin(String username) throws Exception {
        return authTestSupport.signin(username, PASSWORD).path("accessToken").asText();
    }
}
