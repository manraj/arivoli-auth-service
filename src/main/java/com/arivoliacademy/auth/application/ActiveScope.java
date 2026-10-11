package com.arivoliacademy.auth.application;

import com.arivoliacademy.auth.domain.ScopeLevel;
import org.springframework.util.StringUtils;

/**
 * The single scope a session works in. Null ids mean "not narrowed to that level"; a unit always comes with its
 * organization and tenant.
 */
public record ActiveScope(String tenantId, String organizationId, String organizationUnitId) {

    private static final ActiveScope PLATFORM = new ActiveScope(null, null, null);

    public ActiveScope {
        tenantId = trimToNull(tenantId);
        organizationId = trimToNull(organizationId);
        organizationUnitId = trimToNull(organizationUnitId);
    }

    public static ActiveScope platform() {
        return PLATFORM;
    }

    public static ActiveScope of(String tenantId, String organizationId, String organizationUnitId) {
        return new ActiveScope(tenantId, organizationId, organizationUnitId);
    }

    /** False when a narrower id is set without its parent, e.g. a unit without an organization. */
    public boolean isWellFormed() {
        if (organizationUnitId != null && organizationId == null) {
            return false;
        }
        return organizationId == null || tenantId != null;
    }

    public ScopeLevel level() {
        if (organizationUnitId != null) {
            return ScopeLevel.ORGANIZATION_UNIT;
        }
        if (organizationId != null) {
            return ScopeLevel.ORGANIZATION;
        }
        if (tenantId != null) {
            return ScopeLevel.TENANT;
        }
        return ScopeLevel.PLATFORM;
    }

    /**
     * True when an assignment held at {@code assignment} applies inside this scope, i.e. the assignment scope is this
     * scope or one of its ancestors. Roles flow down the hierarchy, never up or sideways.
     */
    public boolean isWithin(ActiveScope assignment) {
        return matches(assignment.tenantId, tenantId)
                && matches(assignment.organizationId, organizationId)
                && matches(assignment.organizationUnitId, organizationUnitId);
    }

    /** True when {@code other} is this scope or lies below it; admins see the users assigned there (D-9). */
    public boolean contains(ActiveScope other) {
        return matches(tenantId, other.tenantId)
                && matches(organizationId, other.organizationId)
                && matches(organizationUnitId, other.organizationUnitId);
    }

    private static boolean matches(String ancestorId, String id) {
        return ancestorId == null || ancestorId.equals(id);
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
