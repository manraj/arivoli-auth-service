package com.arivoliacademy.auth.application;

import com.arivoliacademy.auth.domain.ScopeLevel;
import com.arivoliacademy.auth.infrastructure.persistence.entity.PermissionEntity;
import com.arivoliacademy.auth.infrastructure.persistence.entity.RoleEntity;
import com.arivoliacademy.auth.infrastructure.persistence.entity.UserRoleEntity;
import com.arivoliacademy.auth.infrastructure.persistence.repository.PermissionRepository;
import com.arivoliacademy.auth.infrastructure.persistence.repository.RoleRepository;
import com.arivoliacademy.auth.infrastructure.persistence.repository.UserRoleRepository;
import com.arivoliacademy.maan.core.exception.BadRequestException;
import com.arivoliacademy.maan.core.exception.ConflictException;
import com.arivoliacademy.maan.core.exception.ForbiddenException;
import com.arivoliacademy.maan.core.exception.ResourceNotFoundException;
import com.arivoliacademy.maan.security.model.AuthenticatedUser;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RolePermissionService {

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserRoleRepository userRoleRepository;

    /** Context for the user's default scope (see {@link #defaultScope}). */
    @Transactional(readOnly = true)
    public AuthorizationContext resolveAuthorizationContext(String userId) {
        return resolveAuthorizationContext(userId, null);
    }

    /**
     * Context for {@code requestedScope} when the user may still enter it, otherwise for the default scope. A stale
     * scope (e.g. its assignment was revoked) therefore falls back instead of failing.
     */
    @Transactional(readOnly = true)
    public AuthorizationContext resolveAuthorizationContext(String userId, ActiveScope requestedScope) {
        List<ActiveAssignment> assignments = loadActiveAssignments(userId);
        List<AuthorizationContext.ScopedRoleView> views = assignments.stream().map(ActiveAssignment::view).toList();
        ActiveScope scope = requestedScope != null && canEnter(requestedScope, views)
                ? requestedScope
                : defaultScope(views);

        Set<String> roleCodes = new LinkedHashSet<>();
        Set<Long> roleIds = new LinkedHashSet<>();
        for (ActiveAssignment assignment : assignments) {
            if (scope.isWithin(assignment.view().scope())) {
                roleCodes.add(assignment.view().roleCode());
                roleIds.add(assignment.roleId());
            }
        }

        Set<String> permissions = roleIds.isEmpty()
                ? Set.of()
                : permissionRepository.findPermissionsByRoleIds(roleIds).stream()
                .map(PermissionEntity::getCode)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        return new AuthorizationContext(
                Set.copyOf(roleCodes),
                Set.copyOf(permissions),
                scope.tenantId(),
                scope.organizationId(),
                scope.organizationId() == null ? Set.of() : Set.of(scope.organizationId()),
                scope.organizationUnitId(),
                scope.organizationUnitId() == null ? Set.of() : Set.of(scope.organizationUnitId()),
                views,
                scope
        );
    }

    @Transactional(readOnly = true)
    public boolean canEnter(String userId, ActiveScope scope) {
        return canEnter(scope, loadActiveAssignments(userId).stream().map(ActiveAssignment::view).toList());
    }

    /**
     * A user may enter a scope when one of their assignments (other than the baseline USER role) is held at that scope
     * or above it. Users with only the USER role (customers) work at platform level.
     */
    public boolean canEnter(ActiveScope scope, List<AuthorizationContext.ScopedRoleView> assignments) {
        if (!scope.isWellFormed()) {
            return false;
        }
        List<AuthorizationContext.ScopedRoleView> scoped = assignments.stream()
                .filter(view -> !PlatformRoles.USER.equals(view.roleCode()))
                .toList();
        if (scoped.isEmpty()) {
            return scope.level() == ScopeLevel.PLATFORM;
        }
        return scoped.stream().anyMatch(view -> scope.isWithin(view.scope()));
    }

    /** The broadest scope among the user's assignments; ties go to the oldest assignment. */
    public ActiveScope defaultScope(List<AuthorizationContext.ScopedRoleView> assignments) {
        return assignments.stream()
                .filter(view -> !PlatformRoles.USER.equals(view.roleCode()))
                .min(Comparator.comparing((AuthorizationContext.ScopedRoleView view) -> view.scope().level())
                        .thenComparing(AuthorizationContext.ScopedRoleView::assignmentId))
                .map(AuthorizationContext.ScopedRoleView::scope)
                .orElse(ActiveScope.platform());
    }

    private List<ActiveAssignment> loadActiveAssignments(String userId) {
        List<UserRoleEntity> assignments = userRoleRepository.findByUserIdAndActiveTrue(userId);
        if (assignments.isEmpty()) {
            return List.of();
        }
        Map<Long, RoleEntity> rolesById = roleRepository.findByIdInAndActiveTrue(
                assignments.stream().map(UserRoleEntity::getRoleId).collect(Collectors.toSet())
        ).stream().collect(Collectors.toMap(RoleEntity::getId, Function.identity()));

        return assignments.stream()
                .filter(assignment -> rolesById.containsKey(assignment.getRoleId()))
                .sorted(Comparator.comparing(UserRoleEntity::getId))
                .map(assignment -> new ActiveAssignment(
                        new AuthorizationContext.ScopedRoleView(
                                assignment.getId(),
                                rolesById.get(assignment.getRoleId()).getCode(),
                                assignment.scopedTenantId(),
                                assignment.scopedOrganizationId(),
                                assignment.scopedOrganizationUnitId()
                        ),
                        assignment.getRoleId()
                ))
                .toList();
    }

    private record ActiveAssignment(AuthorizationContext.ScopedRoleView view, Long roleId) {
    }

    @Transactional(readOnly = true)
    public List<RoleEntity> getRolesForUser(String userId) {
        return roleRepository.findActiveRolesByUserId(userId);
    }

    @Transactional(readOnly = true)
    public List<PermissionEntity> getPermissionsForUser(String userId) {
        return permissionRepository.findActivePermissionsByUserId(userId);
    }

    @Transactional
    public void assignDefaultUserRole(String userId) {
        assignRole(userId, PlatformRoles.USER, null, null, null, null);
    }

    @Transactional
    public void assignSuperAdminRole(String userId) {
        assignRole(userId, PlatformRoles.SUPER_ADMIN, null, null, null, null);
    }

    @Transactional
    public UserRoleEntity assignRole(
            String targetUserId,
            String roleCode,
            String tenantId,
            String organizationId,
            String organizationUnitId,
            AuthenticatedUser actor
    ) {
        RoleEntity role = roleRepository.findByCode(roleCode)
                .orElseThrow(() -> new ResourceNotFoundException("Role", roleCode));

        validateScopeForRole(roleCode, tenantId, organizationId, organizationUnitId);
        if (actor != null) {
            validatePrivilegeEscalation(actor, roleCode, tenantId, organizationId, organizationUnitId);
        }

        String tenantKey = blankToEmpty(tenantId);
        String orgKey = blankToEmpty(organizationId);
        String unitKey = blankToEmpty(organizationUnitId);
        if (userRoleRepository.existsByUserIdAndRoleIdAndTenantIdAndOrganizationIdAndOrganizationUnitId(
                targetUserId, role.getId(), tenantKey, orgKey, unitKey
        )) {
            throw new ConflictException("Role assignment already exists for this scope");
        }

        UserRoleEntity entity = UserRoleEntity.builder()
                .userId(targetUserId)
                .roleId(role.getId())
                .tenantId(tenantKey)
                .organizationId(orgKey)
                .organizationUnitId(unitKey)
                .active(true)
                .build();
        return userRoleRepository.save(entity);
    }

    @Transactional
    public void deactivateAssignment(Long assignmentId, String targetUserId, AuthenticatedUser actor) {
        UserRoleEntity assignment = userRoleRepository.findByIdAndUserId(assignmentId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("RoleAssignment", String.valueOf(assignmentId)));
        RoleEntity role = roleRepository.findById(assignment.getRoleId())
                .orElseThrow(() -> new ResourceNotFoundException("Role", String.valueOf(assignment.getRoleId())));
        if (actor != null) {
            validatePrivilegeEscalation(
                    actor,
                    role.getCode(),
                    assignment.scopedTenantId(),
                    assignment.scopedOrganizationId(),
                    assignment.scopedOrganizationUnitId()
            );
        }
        assignment.setActive(false);
        userRoleRepository.save(assignment);
    }

    @Transactional(readOnly = true)
    public List<UserRoleEntity> listAssignments(String userId) {
        return userRoleRepository.findByUserId(userId);
    }

    private void validateScopeForRole(
            String roleCode,
            String tenantId,
            String organizationId,
            String organizationUnitId
    ) {
        boolean tenantRequired = !PlatformRoles.SUPER_ADMIN.equals(roleCode) && !PlatformRoles.USER.equals(roleCode);
        boolean orgRequired = Set.of(
                PlatformRoles.ORG_ADMIN,
                PlatformRoles.ORG_UNIT_ADMIN,
                PlatformRoles.ORG_MANAGER,
                PlatformRoles.ECOM_ADMIN,
                PlatformRoles.ECOM_MANAGER,
                PlatformRoles.STAFF
        ).contains(roleCode);
        boolean unitRequired = PlatformRoles.ORG_UNIT_ADMIN.equals(roleCode)
                || Set.of(PlatformRoles.ECOM_ADMIN, PlatformRoles.ECOM_MANAGER, PlatformRoles.STAFF).contains(roleCode);

        if (tenantRequired && !StringUtils.hasText(tenantId)) {
            throw new BadRequestException("tenantId is required for role " + roleCode);
        }
        if (PlatformRoles.SUPER_ADMIN.equals(roleCode)
                && StringUtils.hasText(organizationId)
                && !StringUtils.hasText(tenantId)) {
            throw new BadRequestException("organizationId requires tenantId");
        }
        if (orgRequired && !StringUtils.hasText(organizationId)) {
            throw new BadRequestException("organizationId is required for role " + roleCode);
        }
        if (unitRequired && !StringUtils.hasText(organizationUnitId)) {
            throw new BadRequestException("organizationUnitId is required for role " + roleCode);
        }
        if (PlatformRoles.TENANT_ADMIN.equals(roleCode)
                && (StringUtils.hasText(organizationId) || StringUtils.hasText(organizationUnitId))) {
            throw new BadRequestException("TENANT_ADMIN must not be organization or unit scoped");
        }
        if (PlatformRoles.ORG_ADMIN.equals(roleCode) && StringUtils.hasText(organizationUnitId)) {
            throw new BadRequestException("ORG_ADMIN must not be organization-unit scoped");
        }
        if (StringUtils.hasText(organizationUnitId) && !StringUtils.hasText(organizationId)) {
            throw new BadRequestException("organizationUnitId requires organizationId");
        }
    }

    private void validatePrivilegeEscalation(
            AuthenticatedUser actor,
            String roleCode,
            String tenantId,
            String organizationId,
            String organizationUnitId
    ) {
        if (actor.hasRole(PlatformRoles.SUPER_ADMIN)) {
            return;
        }
        if (PlatformRoles.SUPER_ADMIN.equals(roleCode)) {
            throw new ForbiddenException("Only SUPER_ADMIN can assign SUPER_ADMIN");
        }
        if (actor.hasRole(PlatformRoles.TENANT_ADMIN)) {
            if (!StringUtils.hasText(actor.tenantId()) || !actor.tenantId().equals(tenantId)) {
                throw new ForbiddenException("Cannot assign roles outside your tenant");
            }
            return;
        }
        if (actor.hasRole(PlatformRoles.ORG_ADMIN)) {
            if (Set.of(PlatformRoles.SUPER_ADMIN, PlatformRoles.TENANT_ADMIN, PlatformRoles.ORG_ADMIN).contains(roleCode)) {
                throw new ForbiddenException("ORG_ADMIN cannot assign " + roleCode);
            }
            if (!StringUtils.hasText(actor.tenantId()) || !actor.tenantId().equals(tenantId)) {
                throw new ForbiddenException("Cannot assign roles outside your tenant");
            }
            if (StringUtils.hasText(organizationId)
                    && !Objects.equals(actor.organizationId(), organizationId)
                    && (actor.organizationIds() == null || !actor.organizationIds().contains(organizationId))) {
                throw new ForbiddenException("Cannot assign roles outside your organization");
            }
            return;
        }
        if (actor.hasRole(PlatformRoles.ORG_UNIT_ADMIN)) {
            Set<String> forbidden = Set.of(
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN
            );
            if (forbidden.contains(roleCode)) {
                throw new ForbiddenException("ORG_UNIT_ADMIN cannot assign " + roleCode);
            }
            if (!StringUtils.hasText(actor.tenantId()) || !actor.tenantId().equals(tenantId)) {
                throw new ForbiddenException("Cannot assign roles outside your tenant");
            }
            if (StringUtils.hasText(organizationId)
                    && !Objects.equals(actor.organizationId(), organizationId)
                    && (actor.organizationIds() == null || !actor.organizationIds().contains(organizationId))) {
                throw new ForbiddenException("Cannot assign roles outside your organization");
            }
            if (StringUtils.hasText(organizationUnitId)
                    && !Objects.equals(actor.organizationUnitId(), organizationUnitId)
                    && (actor.organizationUnitIds() == null || !actor.organizationUnitIds().contains(organizationUnitId))) {
                throw new ForbiddenException("Cannot assign roles outside your organization unit");
            }
            return;
        }
        throw new ForbiddenException("Not allowed to assign roles");
    }

    private static String blankToEmpty(String value) {
        return StringUtils.hasText(value) ? value.trim() : "";
    }
}
