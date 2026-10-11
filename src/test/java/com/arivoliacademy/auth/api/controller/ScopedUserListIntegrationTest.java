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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** D-9: each admin level sees the users assigned at that level or below it. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ScopedUserListIntegrationTest {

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
    private String staffA1Id;
    private String staffA2Id;

    @BeforeEach
    void setUp() throws Exception {
        authTestSupport = new AuthTestSupport(mockMvc, objectMapper);
        assign(createUser("root.users"), PlatformRoles.SUPER_ADMIN, null, null, null);
        assign(createUser("tenant.admin"), PlatformRoles.TENANT_ADMIN, "tenant-a", null, null);
        assign(createUser("org.admin"), PlatformRoles.ORG_ADMIN, "tenant-a", "org-a", null);
        assign(createUser("store.admin"), PlatformRoles.ORG_UNIT_ADMIN, "tenant-a", "org-a", "unit-a1");
        staffA1Id = createUser("staff.a1");
        assign(staffA1Id, PlatformRoles.STAFF, "tenant-a", "org-a", "unit-a1");
        staffA2Id = createUser("staff.a2");
        assign(staffA2Id, PlatformRoles.STAFF, "tenant-a", "org-a", "unit-a2");
        assign(createUser("staff.b"), PlatformRoles.STAFF, "tenant-b", "org-b", "unit-b");
        createUser("shopper");
    }

    @Test
    void platformAdminSeesEveryoneIncludingCustomers() throws Exception {
        JsonNode page = listUsers(signin("root.users"), "");

        assertThat(usernames(page)).contains(
                "root.users", "tenant.admin", "org.admin", "store.admin", "staff.a1", "staff.a2", "staff.b", "shopper");
        assertThat(roleCodes(userNamed(page, "shopper"))).containsExactly(PlatformRoles.USER);
        assertThat(roleCodes(userNamed(page, "staff.a1"))).containsExactlyInAnyOrder(PlatformRoles.USER, PlatformRoles.STAFF);
    }

    @Test
    void tenantAdminSeesOnlyUsersAssignedInTheTenant() throws Exception {
        JsonNode page = listUsers(signin("tenant.admin"), "");

        assertThat(usernames(page)).containsExactlyInAnyOrder(
                "tenant.admin", "org.admin", "store.admin", "staff.a1", "staff.a2");
        JsonNode staff = userNamed(page, "staff.a1");
        assertThat(roleCodes(staff)).containsExactly(PlatformRoles.STAFF);
        JsonNode scope = staff.path("assignments").get(0).path("scope");
        assertThat(scope.path("level").asText()).isEqualTo("ORGANIZATION_UNIT");
        assertThat(scope.path("organizationUnitId").asText()).isEqualTo("unit-a1");
    }

    @Test
    void organizationAdminSeesUsersOfTheOrganizationAndItsStores() throws Exception {
        JsonNode page = listUsers(signin("org.admin"), "");

        assertThat(usernames(page)).containsExactlyInAnyOrder("org.admin", "store.admin", "staff.a1", "staff.a2");
    }

    @Test
    void storeAdminSeesOnlyUsersOfTheStore() throws Exception {
        JsonNode page = listUsers(signin("store.admin"), "");

        assertThat(usernames(page)).containsExactlyInAnyOrder("store.admin", "staff.a1");
        assertThat(page.path("totalElements").asLong()).isEqualTo(2);
    }

    @Test
    void filtersByRoleSearchAndStatusInsideTheScope() throws Exception {
        String token = signin("tenant.admin");

        assertThat(usernames(listUsers(token, "?roleCode=staff"))).containsExactlyInAnyOrder("staff.a1", "staff.a2");
        assertThat(usernames(listUsers(token, "?search=A2"))).containsExactly("staff.a2");
        assertThat(usernames(listUsers(token, "?status=ACTIVE&roleCode=ORG_ADMIN"))).containsExactly("org.admin");
        assertThat(usernames(listUsers(token, "?roleCode=UNKNOWN"))).isEmpty();
        assertThat(usernames(listUsers(token, "?roleCode=USER"))).isEmpty();
    }

    @Test
    void pagesReportTotalsForTheScope() throws Exception {
        JsonNode page = listUsers(signin("tenant.admin"), "?page=1&size=2");

        assertThat(page.path("totalElements").asLong()).isEqualTo(5);
        assertThat(page.path("totalPages").asInt()).isEqualTo(3);
        assertThat(page.path("content")).hasSize(2);
    }

    @Test
    void usersWithoutUserViewCannotList() throws Exception {
        mockMvc.perform(get("/v1/users").header("Authorization", "Bearer " + signin("staff.a1")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/users").header("Authorization", "Bearer " + signin("shopper")))
                .andExpect(status().isForbidden());
    }

    @Test
    void roleAssignmentsOutsideTheCallersScopeAreHidden() throws Exception {
        String storeToken = signin("store.admin");

        mockMvc.perform(get("/v1/users/{userId}/role-assignments", staffA2Id)
                        .header("Authorization", "Bearer " + storeToken))
                .andExpect(status().isNotFound());

        MvcResult result = mockMvc.perform(get("/v1/users/{userId}/role-assignments", staffA1Id)
                        .header("Authorization", "Bearer " + storeToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode assignments = objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
        assertThat(assignments).hasSize(1);
        assertThat(assignments.get(0).path("roleCode").asText()).isEqualTo(PlatformRoles.STAFF);
    }

    private String createUser(String username) throws Exception {
        authTestSupport.signup(username, username + "@example.com");
        return authUserRepository.findByUsername(username).orElseThrow().getId();
    }

    private void assign(String userId, String roleCode, String tenantId, String organizationId, String unitId) {
        rolePermissionService.assignRole(userId, roleCode, tenantId, organizationId, unitId, null);
    }

    private String signin(String username) throws Exception {
        return authTestSupport.signin(username, PASSWORD).path("accessToken").asText();
    }

    private JsonNode listUsers(String accessToken, String query) throws Exception {
        MvcResult result = mockMvc.perform(get("/v1/users" + query).header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    private static List<String> usernames(JsonNode page) {
        List<String> names = new ArrayList<>();
        page.path("content").forEach(user -> names.add(user.path("username").asText()));
        return names;
    }

    private static JsonNode userNamed(JsonNode page, String username) {
        for (JsonNode user : page.path("content")) {
            if (username.equals(user.path("username").asText())) {
                return user;
            }
        }
        throw new AssertionError("No user " + username);
    }

    private static List<String> roleCodes(JsonNode user) {
        List<String> codes = new ArrayList<>();
        user.path("assignments").forEach(assignment -> codes.add(assignment.path("roleCode").asText()));
        return codes;
    }
}
