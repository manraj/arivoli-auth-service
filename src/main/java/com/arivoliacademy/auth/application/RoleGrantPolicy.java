package com.arivoliacademy.auth.application;

import com.arivoliacademy.auth.domain.ScopeLevel;
import com.arivoliacademy.maan.core.exception.BadRequestException;
import com.arivoliacademy.maan.core.exception.ForbiddenException;
import com.arivoliacademy.maan.core.exception.ResourceNotFoundException;
import com.arivoliacademy.maan.security.model.AuthenticatedUser;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Who may grant or revoke which role where (D-9). An admin manages roles only inside their active level, each role at
 * its own level, and never their own assignments. The customer role ({@code USER}) is never granted by hand.
 */
@Component
public class RoleGrantPolicy {

    /** Grantable roles in hierarchy order, each with the level it is held at. */
    static final Map<String, ScopeLevel> ROLE_LEVELS = roleLevels();

    private static final Set<String> TENANT_ADMIN_GRANTS = Set.of(
            PlatformRoles.TENANT_ADMIN, PlatformRoles.ORG_ADMIN, PlatformRoles.ORG_MANAGER,
            PlatformRoles.ORG_UNIT_ADMIN, PlatformRoles.ECOM_ADMIN, PlatformRoles.ECOM_MANAGER, PlatformRoles.STAFF);
    private static final Set<String> ORG_ADMIN_GRANTS = Set.of(
            PlatformRoles.ORG_MANAGER, PlatformRoles.ORG_UNIT_ADMIN,
            PlatformRoles.ECOM_ADMIN, PlatformRoles.ECOM_MANAGER, PlatformRoles.STAFF);
    private static final Set<String> ORG_UNIT_ADMIN_GRANTS = Set.of(
            PlatformRoles.ECOM_ADMIN, PlatformRoles.ECOM_MANAGER, PlatformRoles.STAFF);

    /** Roles the actor may grant at their active level or below, in hierarchy order. */
    public List<GrantableRole> grantableRoles(AuthenticatedUser actor) {
        ScopeLevel activeLevel = activeScopeOf(actor).level();
        Set<String> allowed = allowedRoles(actor);
        return ROLE_LEVELS.entrySet().stream()
                .filter(entry -> allowed.contains(entry.getKey()))
                .filter(entry -> entry.getValue().compareTo(activeLevel) >= 0)
                .map(entry -> new GrantableRole(entry.getKey(), entry.getValue()))
                .toList();
    }

    /** Throws unless the actor may grant or revoke {@code roleCode} for {@code targetUserId} at {@code target}. */
    public void requireCanManage(AuthenticatedUser actor, String targetUserId, String roleCode, ActiveScope target) {
        if (actor.userId().equals(targetUserId)) {
            throw new ForbiddenException("You cannot change your own access");
        }
        ScopeLevel roleLevel = ROLE_LEVELS.get(roleCode);
        if (roleLevel == null || !allowedRoles(actor).contains(roleCode)) {
            throw new ForbiddenException("You cannot grant or revoke " + roleCode);
        }
        if (target.level() != roleLevel) {
            throw new BadRequestException(roleCode + " is held at " + roleLevel + " level");
        }
        if (!activeScopeOf(actor).contains(target)) {
            throw new ForbiddenException("You can only manage access inside your current level");
        }
    }

    /**
     * Throws unless the actor may change the account itself (activate / deactivate): the target must hold a role inside
     * the actor's level, and every role they hold must be one the actor manages. Customers with no other role can only
     * be changed from platform level.
     */
    public void requireCanManageAccount(AuthenticatedUser actor, String targetUserId, List<HeldRole> heldRoles) {
        if (actor.userId().equals(targetUserId)) {
            throw new ForbiddenException("You cannot change your own account");
        }
        ActiveScope active = activeScopeOf(actor);
        if (active.level() != ScopeLevel.PLATFORM
                && heldRoles.stream().noneMatch(held -> active.contains(held.scope()))) {
            throw new ResourceNotFoundException("AuthUser", targetUserId);
        }
        heldRoles.forEach(held -> requireCanManage(actor, targetUserId, held.roleCode(), held.scope()));
    }

    private static Set<String> allowedRoles(AuthenticatedUser actor) {
        if (actor.hasRole(PlatformRoles.SUPER_ADMIN)) {
            return ROLE_LEVELS.keySet();
        }
        if (actor.hasRole(PlatformRoles.TENANT_ADMIN)) {
            return TENANT_ADMIN_GRANTS;
        }
        if (actor.hasRole(PlatformRoles.ORG_ADMIN)) {
            return ORG_ADMIN_GRANTS;
        }
        if (actor.hasRole(PlatformRoles.ORG_UNIT_ADMIN)) {
            return ORG_UNIT_ADMIN_GRANTS;
        }
        return Set.of();
    }

    private static ActiveScope activeScopeOf(AuthenticatedUser actor) {
        return ActiveScope.of(actor.tenantId(), actor.organizationId(), actor.organizationUnitId());
    }

    private static Map<String, ScopeLevel> roleLevels() {
        Map<String, ScopeLevel> levels = new LinkedHashMap<>();
        levels.put(PlatformRoles.SUPER_ADMIN, ScopeLevel.PLATFORM);
        levels.put(PlatformRoles.TENANT_ADMIN, ScopeLevel.TENANT);
        levels.put(PlatformRoles.ORG_ADMIN, ScopeLevel.ORGANIZATION);
        levels.put(PlatformRoles.ORG_MANAGER, ScopeLevel.ORGANIZATION);
        levels.put(PlatformRoles.ORG_UNIT_ADMIN, ScopeLevel.ORGANIZATION_UNIT);
        levels.put(PlatformRoles.ECOM_ADMIN, ScopeLevel.ORGANIZATION_UNIT);
        levels.put(PlatformRoles.ECOM_MANAGER, ScopeLevel.ORGANIZATION_UNIT);
        levels.put(PlatformRoles.STAFF, ScopeLevel.ORGANIZATION_UNIT);
        return Collections.unmodifiableMap(levels);
    }

    public record GrantableRole(String roleCode, ScopeLevel level) {
    }

    /** An active staff role a user holds at one place. */
    public record HeldRole(String roleCode, ActiveScope scope) {
    }
}
