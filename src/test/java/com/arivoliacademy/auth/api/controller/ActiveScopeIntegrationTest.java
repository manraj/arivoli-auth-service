package com.arivoliacademy.auth.api.controller;

import com.arivoliacademy.auth.application.RolePermissionService;
import com.arivoliacademy.auth.application.TokenService;
import com.arivoliacademy.auth.infrastructure.persistence.entity.UserRoleEntity;
import com.arivoliacademy.auth.infrastructure.persistence.repository.AuthUserRepository;
import com.arivoliacademy.auth.infrastructure.persistence.repository.RefreshTokenRepository;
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
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ActiveScopeIntegrationTest {

    private static final String PASSWORD = "Password123!";
    private static final String TENANT_A = "tenant-a";
    private static final String ORG_A = "org-a";
    private static final String UNIT_A = "unit-a";
    private static final String TENANT_B = "tenant-b";
    private static final String ORG_B = "org-b";
    private static final String UNIT_B = "unit-b";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuthUserRepository authUserRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private RolePermissionService rolePermissionService;

    @Autowired
    private TokenService tokenService;

    private AuthTestSupport authTestSupport;

    @BeforeEach
    void setUp() {
        authTestSupport = new AuthTestSupport(mockMvc, objectMapper);
    }

    @Test
    void loginUsesBroadestScopeWithOnlyItsRoles() throws Exception {
        String userId = createUser("multi.scope");
        assign(userId, PlatformRoles.TENANT_ADMIN, TENANT_A, null, null);
        assign(userId, PlatformRoles.STAFF, TENANT_B, ORG_B, UNIT_B);

        JsonNode signin = authTestSupport.signin("multi.scope", PASSWORD);
        JsonNode user = signin.path("user");

        assertThat(user.path("scopeLevel").asText()).isEqualTo("TENANT");
        assertThat(user.path("tenantId").asText()).isEqualTo(TENANT_A);
        assertThat(isAbsent(user.path("organizationUnitId"))).isTrue();
        assertThat(texts(user.path("roles"))).contains(PlatformRoles.TENANT_ADMIN, PlatformRoles.USER)
                .doesNotContain(PlatformRoles.STAFF);

        JsonNode me = getWithToken("/v1/me", signin.path("accessToken").asText());
        assertThat(me.path("scopeLevel").asText()).isEqualTo("TENANT");
        assertThat(me.path("tenantId").asText()).isEqualTo(TENANT_A);
        assertThat(texts(me.path("roles"))).doesNotContain(PlatformRoles.STAFF);
    }

    @Test
    void storeStaffLandsInTheirStore() throws Exception {
        String userId = createUser("store.staff");
        assign(userId, PlatformRoles.STAFF, TENANT_B, ORG_B, UNIT_B);

        JsonNode user = authTestSupport.signin("store.staff", PASSWORD).path("user");

        assertThat(user.path("scopeLevel").asText()).isEqualTo("ORGANIZATION_UNIT");
        assertThat(user.path("tenantId").asText()).isEqualTo(TENANT_B);
        assertThat(user.path("organizationId").asText()).isEqualTo(ORG_B);
        assertThat(user.path("organizationUnitId").asText()).isEqualTo(UNIT_B);
        assertThat(texts(user.path("organizationUnitIds"))).containsExactly(UNIT_B);
        assertThat(texts(user.path("roles"))).containsExactlyInAnyOrder(PlatformRoles.STAFF, PlatformRoles.USER);
    }

    @Test
    void customerWorksAtPlatformLevel() throws Exception {
        JsonNode user = authTestSupport.signup("plain.customer", "customer@example.com").path("user");

        assertThat(user.path("scopeLevel").asText()).isEqualTo("PLATFORM");
        assertThat(isAbsent(user.path("tenantId"))).isTrue();
        assertThat(texts(user.path("roles"))).containsExactly(PlatformRoles.USER);
    }

    @Test
    void superAdminStartsAtPlatformLevel() throws Exception {
        JsonNode user = authTestSupport.setupSuperAdmin("root.admin", "root@example.com").path("user");

        assertThat(user.path("scopeLevel").asText()).isEqualTo("PLATFORM");
        assertThat(isAbsent(user.path("tenantId"))).isTrue();
        assertThat(texts(user.path("roles"))).contains(PlatformRoles.SUPER_ADMIN);
    }

    @Test
    void refreshKeepsStoredScopeAndRolesFlowDown() throws Exception {
        String userId = createUser("tenant.admin");
        assign(userId, PlatformRoles.TENANT_ADMIN, TENANT_A, null, null);
        String refreshToken = authTestSupport.signin("tenant.admin", PASSWORD).path("refreshToken").asText();

        storeScope(refreshToken, TENANT_A, ORG_A, UNIT_A);
        JsonNode refreshed = refresh(refreshToken);
        JsonNode user = refreshed.path("user");

        assertThat(user.path("scopeLevel").asText()).isEqualTo("ORGANIZATION_UNIT");
        assertThat(user.path("organizationUnitId").asText()).isEqualTo(UNIT_A);
        assertThat(texts(user.path("roles"))).contains(PlatformRoles.TENANT_ADMIN);

        JsonNode refreshedAgain = refresh(refreshed.path("refreshToken").asText());
        assertThat(refreshedAgain.path("user").path("organizationUnitId").asText()).isEqualTo(UNIT_A);
    }

    @Test
    void rolesDoNotLeakSidewaysAndRevokedScopeFallsBack() throws Exception {
        String userId = createUser("two.tenants");
        assign(userId, PlatformRoles.TENANT_ADMIN, TENANT_A, null, null);
        UserRoleEntity staff = assign(userId, PlatformRoles.STAFF, TENANT_B, ORG_B, UNIT_B);
        String refreshToken = authTestSupport.signin("two.tenants", PASSWORD).path("refreshToken").asText();

        storeScope(refreshToken, TENANT_B, ORG_B, UNIT_B);
        JsonNode inStore = refresh(refreshToken);
        assertThat(inStore.path("user").path("tenantId").asText()).isEqualTo(TENANT_B);
        assertThat(texts(inStore.path("user").path("roles"))).contains(PlatformRoles.STAFF)
                .doesNotContain(PlatformRoles.TENANT_ADMIN);

        rolePermissionService.deactivateAssignment(staff.getId(), userId, null);
        JsonNode afterRevoke = refresh(inStore.path("refreshToken").asText());
        assertThat(afterRevoke.path("user").path("scopeLevel").asText()).isEqualTo("TENANT");
        assertThat(afterRevoke.path("user").path("tenantId").asText()).isEqualTo(TENANT_A);
    }

    @Test
    void refreshIntoUnassignedScopeFallsBackToDefault() throws Exception {
        String userId = createUser("org.admin");
        assign(userId, PlatformRoles.ORG_ADMIN, TENANT_A, ORG_A, null);
        String refreshToken = authTestSupport.signin("org.admin", PASSWORD).path("refreshToken").asText();

        storeScope(refreshToken, TENANT_B, null, null);
        JsonNode user = refresh(refreshToken).path("user");

        assertThat(user.path("scopeLevel").asText()).isEqualTo("ORGANIZATION");
        assertThat(user.path("tenantId").asText()).isEqualTo(TENANT_A);
        assertThat(user.path("organizationId").asText()).isEqualTo(ORG_A);
    }

    @Test
    void myScopesListsAssignmentsAndActiveScope() throws Exception {
        String userId = createUser("scopes.user");
        assign(userId, PlatformRoles.TENANT_ADMIN, TENANT_A, null, null);
        assign(userId, PlatformRoles.STAFF, TENANT_B, ORG_B, UNIT_B);
        String accessToken = authTestSupport.signin("scopes.user", PASSWORD).path("accessToken").asText();

        JsonNode scopes = getWithToken("/v1/me/scopes", accessToken);

        assertThat(scopes.path("active").path("level").asText()).isEqualTo("TENANT");
        assertThat(scopes.path("active").path("tenantId").asText()).isEqualTo(TENANT_A);
        List<String> summaries = new ArrayList<>();
        scopes.path("assignments").forEach(assignment -> summaries.add(
                assignment.path("roleCode").asText() + "@" + assignment.path("scope").path("level").asText()));
        assertThat(summaries).containsExactlyInAnyOrder(
                "USER@PLATFORM", "TENANT_ADMIN@TENANT", "STAFF@ORGANIZATION_UNIT");
    }

    @Test
    void switchDownIntoOwnTenantKeepsRolesAndRotatesRefreshToken() throws Exception {
        String userId = createUser("switch.down");
        assign(userId, PlatformRoles.TENANT_ADMIN, TENANT_A, null, null);
        JsonNode signin = authTestSupport.signin("switch.down", PASSWORD);
        String oldRefreshToken = signin.path("refreshToken").asText();

        JsonNode switched = switchScope(signin, TENANT_A, ORG_A, UNIT_A, 200);
        JsonNode user = switched.path("user");
        assertThat(user.path("scopeLevel").asText()).isEqualTo("ORGANIZATION_UNIT");
        assertThat(user.path("organizationUnitId").asText()).isEqualTo(UNIT_A);
        assertThat(texts(user.path("roles"))).contains(PlatformRoles.TENANT_ADMIN);

        JsonNode me = getWithToken("/v1/me", switched.path("accessToken").asText());
        assertThat(me.path("organizationUnitId").asText()).isEqualTo(UNIT_A);

        mockMvc.perform(post("/v1/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + oldRefreshToken + "\"}"))
                .andExpect(status().isUnauthorized());
        JsonNode refreshed = refresh(switched.path("refreshToken").asText());
        assertThat(refreshed.path("user").path("organizationUnitId").asText()).isEqualTo(UNIT_A);
    }

    @Test
    void switchToAnotherAssignmentUsesOnlyThatAssignmentsRoles() throws Exception {
        String userId = createUser("switch.store");
        assign(userId, PlatformRoles.TENANT_ADMIN, TENANT_A, null, null);
        assign(userId, PlatformRoles.STAFF, TENANT_B, ORG_B, UNIT_B);
        JsonNode signin = authTestSupport.signin("switch.store", PASSWORD);

        JsonNode user = switchScope(signin, TENANT_B, ORG_B, UNIT_B, 200).path("user");

        assertThat(user.path("tenantId").asText()).isEqualTo(TENANT_B);
        assertThat(texts(user.path("roles"))).containsExactlyInAnyOrder(PlatformRoles.STAFF, PlatformRoles.USER);
    }

    @Test
    void switchOutsideAssignmentsIsForbidden() throws Exception {
        String userId = createUser("switch.sideways");
        assign(userId, PlatformRoles.ORG_ADMIN, TENANT_A, ORG_A, null);
        JsonNode signin = authTestSupport.signin("switch.sideways", PASSWORD);

        switchScope(signin, TENANT_A, null, null, 403);
        switchScope(signin, TENANT_B, ORG_B, null, 403);
    }

    @Test
    void switchRejectsUnitWithoutOrganization() throws Exception {
        String userId = createUser("switch.malformed");
        assign(userId, PlatformRoles.TENANT_ADMIN, TENANT_A, null, null);
        JsonNode signin = authTestSupport.signin("switch.malformed", PASSWORD);

        switchScope(signin, TENANT_A, null, UNIT_A, 400);
    }

    @Test
    void switchRejectsAnotherUsersRefreshToken() throws Exception {
        String ownerId = createUser("switch.owner");
        assign(ownerId, PlatformRoles.TENANT_ADMIN, TENANT_A, null, null);
        createUser("switch.intruder");
        String ownersRefreshToken = authTestSupport.signin("switch.owner", PASSWORD).path("refreshToken").asText();
        String intruderAccessToken = authTestSupport.signin("switch.intruder", PASSWORD).path("accessToken").asText();

        mockMvc.perform(post("/v1/me/scope")
                        .header("Authorization", "Bearer " + intruderAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenantId\":\"%s\",\"refreshToken\":\"%s\"}".formatted(TENANT_A, ownersRefreshToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void superAdminCanEnterAnyTenant() throws Exception {
        JsonNode setup = authTestSupport.setupSuperAdmin("root.switch", "root.switch@example.com");

        JsonNode user = switchScope(setup, TENANT_B, null, null, 200).path("user");

        assertThat(user.path("scopeLevel").asText()).isEqualTo("TENANT");
        assertThat(user.path("tenantId").asText()).isEqualTo(TENANT_B);
        assertThat(texts(user.path("roles"))).contains(PlatformRoles.SUPER_ADMIN);
    }

    private JsonNode switchScope(JsonNode session, String tenantId, String organizationId, String unitId, int expectedStatus)
            throws Exception {
        var body = objectMapper.createObjectNode()
                .put("tenantId", tenantId)
                .put("organizationId", organizationId)
                .put("organizationUnitId", unitId)
                .put("refreshToken", session.path("refreshToken").asText());
        MvcResult result = mockMvc.perform(post("/v1/me/scope")
                        .header("Authorization", "Bearer " + session.path("accessToken").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.toString()))
                .andExpect(status().is(expectedStatus))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    private String createUser(String username) throws Exception {
        authTestSupport.signup(username, username + "@example.com");
        return authUserRepository.findByUsername(username).orElseThrow().getId();
    }

    private UserRoleEntity assign(String userId, String roleCode, String tenantId, String organizationId, String unitId) {
        return rolePermissionService.assignRole(userId, roleCode, tenantId, organizationId, unitId, null);
    }

    /** Simulates a session that switched scope; the switch endpoint arrives in Slice A2. */
    private void storeScope(String refreshToken, String tenantId, String organizationId, String unitId) {
        var token = refreshTokenRepository.findByTokenHash(tokenService.hashToken(refreshToken)).orElseThrow();
        token.setScopeTenantId(tenantId);
        token.setScopeOrganizationId(organizationId);
        token.setScopeOrganizationUnitId(unitId);
        refreshTokenRepository.save(token);
    }

    private JsonNode refresh(String refreshToken) throws Exception {
        MvcResult result = mockMvc.perform(post("/v1/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(refreshToken)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    private JsonNode getWithToken(String path, String accessToken) throws Exception {
        MvcResult result = mockMvc.perform(get(path).header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    private static List<String> texts(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(node -> values.add(node.asText()));
        return values;
    }

    private static boolean isAbsent(JsonNode node) {
        return node.isMissingNode() || node.isNull();
    }
}
