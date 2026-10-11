package com.arivoliacademy.auth.api.controller;

import com.arivoliacademy.auth.application.RolePermissionService;
import com.arivoliacademy.auth.infrastructure.persistence.repository.AuthUserRepository;
import com.arivoliacademy.auth.support.AuthTestSupport;
import com.arivoliacademy.maan.security.jwt.JwtTokenProvider;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LightweightTokenIntegrationTest {

    private static final String PASSWORD = "Password123!";
    private static final int MAX_TOKEN_BYTES = 1024;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuthUserRepository authUserRepository;

    @Autowired
    private RolePermissionService rolePermissionService;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private AuthTestSupport authTestSupport;

    @BeforeEach
    void setUp() {
        authTestSupport = new AuthTestSupport(mockMvc, objectMapper);
    }

    @Test
    void superAdminTokenCarriesRolesAndScopeButNoPermissions() throws Exception {
        String accessToken = authTestSupport.setupSuperAdmin("root.light", "root.light@example.com")
                .path("accessToken").asText();

        JsonNode claims = payloadOf(accessToken);

        assertThat(accessToken.getBytes(StandardCharsets.UTF_8).length).isLessThan(MAX_TOKEN_BYTES);
        assertThat(claims.has("permissions")).isFalse();
        assertThat(claims.has("organizationIds")).isFalse();
        assertThat(claims.has("organizationUnitIds")).isFalse();
        assertThat(texts(claims.path("roles"))).contains(PlatformRoles.SUPER_ADMIN);
        assertThat(claims.path("scopeLevel").asText()).isEqualTo("PLATFORM");
    }

    @Test
    void sessionStillReturnsTheFullPermissionList() throws Exception {
        String userId = createUser("tenant.light");
        rolePermissionService.assignRole(userId, PlatformRoles.TENANT_ADMIN, "tenant-a", null, null, null);
        String accessToken = authTestSupport.signin("tenant.light", PASSWORD).path("accessToken").asText();

        JsonNode me = getData("/v1/me", accessToken);

        assertThat(payloadOf(accessToken).has("permissions")).isFalse();
        assertThat(texts(me.path("permissions"))).contains("ROLE_VIEW", "ROLE_ASSIGN");
    }

    @Test
    void permissionChecksResolvePermissionsFromRoles() throws Exception {
        String adminId = createUser("tenant.checker");
        rolePermissionService.assignRole(adminId, PlatformRoles.TENANT_ADMIN, "tenant-a", null, null, null);
        String targetId = createUser("tenant.target");
        rolePermissionService.assignRole(targetId, PlatformRoles.ORG_ADMIN, "tenant-a", "org-a", null, null);
        String adminToken = authTestSupport.signin("tenant.checker", PASSWORD).path("accessToken").asText();

        mockMvc.perform(get("/v1/users/{userId}/role-assignments", targetId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void serviceTokenReadsTheRolePermissionMap() throws Exception {
        String serviceToken = jwtTokenProvider.issueServiceToken("ecommerce-service", Duration.ofMinutes(1));

        JsonNode roles = getData("/v1/role-permissions", serviceToken).path("roles");

        assertThat(texts(roles.path(PlatformRoles.TENANT_ADMIN))).contains("ROLE_VIEW", "ROLE_ASSIGN");
        assertThat(roles.has(PlatformRoles.SERVICE)).isFalse();
    }

    @Test
    void rolePermissionMapIsNotOpenToUsersOrAnonymousCallers() throws Exception {
        createUser("plain.light");
        String userToken = authTestSupport.signin("plain.light", PASSWORD).path("accessToken").asText();

        mockMvc.perform(get("/v1/role-permissions").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/role-permissions"))
                .andExpect(status().isUnauthorized());
    }

    private String createUser(String username) throws Exception {
        authTestSupport.signup(username, username + "@example.com");
        return authUserRepository.findByUsername(username).orElseThrow().getId();
    }

    private JsonNode getData(String path, String accessToken) throws Exception {
        MvcResult result = mockMvc.perform(get(path).header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    private JsonNode payloadOf(String jwt) throws Exception {
        return objectMapper.readTree(Base64.getUrlDecoder().decode(jwt.split("\\.")[1]));
    }

    private static List<String> texts(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(node -> values.add(node.asText()));
        return values;
    }
}
