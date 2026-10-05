package com.arivoliacademy.auth.application;

import com.arivoliacademy.auth.domain.ScopeLevel;

import java.util.List;
import java.util.Set;

/**
 * Effective authorization material embedded into access tokens, computed for one {@link ActiveScope}: roles and
 * permissions come only from assignments held at that scope or above it. {@code assignments} lists every active
 * assignment of the user, regardless of scope.
 */
public record AuthorizationContext(
        Set<String> roles,
        Set<String> permissions,
        String tenantId,
        String organizationId,
        Set<String> organizationIds,
        String organizationUnitId,
        Set<String> organizationUnitIds,
        List<ScopedRoleView> assignments,
        ActiveScope scope
) {
    public ScopeLevel scopeLevel() {
        return scope.level();
    }

    public record ScopedRoleView(
            Long assignmentId,
            String roleCode,
            String tenantId,
            String organizationId,
            String organizationUnitId
    ) {
        public ActiveScope scope() {
            return ActiveScope.of(tenantId, organizationId, organizationUnitId);
        }
    }
}
