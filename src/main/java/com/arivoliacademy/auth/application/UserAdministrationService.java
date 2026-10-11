package com.arivoliacademy.auth.application;

import com.arivoliacademy.auth.api.dto.request.CreateUserRequest;
import com.arivoliacademy.auth.api.dto.response.ScopedUserResponse;
import com.arivoliacademy.auth.domain.AuthUserStatus;
import com.arivoliacademy.auth.infrastructure.persistence.entity.AuthUserEntity;
import com.arivoliacademy.auth.infrastructure.persistence.entity.RoleEntity;
import com.arivoliacademy.auth.infrastructure.persistence.entity.UserRoleEntity;
import com.arivoliacademy.auth.infrastructure.persistence.repository.AuthUserRepository;
import com.arivoliacademy.auth.infrastructure.persistence.repository.RoleRepository;
import com.arivoliacademy.auth.infrastructure.persistence.repository.UserRoleRepository;
import com.arivoliacademy.maan.core.exception.BadRequestException;
import com.arivoliacademy.maan.core.exception.ResourceNotFoundException;
import com.arivoliacademy.maan.security.context.CurrentUserContext;
import com.arivoliacademy.maan.security.model.AuthenticatedUser;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Admin-managed accounts (D-9): created with a temporary password and a first role, activated and deactivated, never deleted. */
@Service
@RequiredArgsConstructor
public class UserAdministrationService {

    private static final Set<AuthUserStatus> SETTABLE_STATUSES = Set.of(AuthUserStatus.ACTIVE, AuthUserStatus.INACTIVE);

    private final AuthService authService;
    private final AuthUserRepository authUserRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;
    private final RolePermissionService rolePermissionService;
    private final RoleGrantPolicy roleGrantPolicy;
    private final ScopedUserService scopedUserService;

    @Transactional
    public ScopedUserResponse createUser(CreateUserRequest request) {
        AuthenticatedUser actor = CurrentUserContext.getRequiredUser();
        String roleCode = request.roleCode().trim().toUpperCase(Locale.ROOT);
        ActiveScope place = ActiveScope.of(request.tenantId(), request.organizationId(), request.organizationUnitId());
        roleGrantPolicy.requireCanManage(actor, null, roleCode, place);
        authService.validateUniqueUser(request.username(), request.email());

        AuthUserEntity user = authService.createUser(
                request.username(),
                request.email(),
                request.temporaryPassword(),
                request.displayName(),
                AuthUserStatus.ACTIVE,
                false
        );
        user.setPasswordChangeRequired(true);
        authUserRepository.save(user);

        rolePermissionService.assignDefaultUserRole(user.getId());
        rolePermissionService.assignRole(
                user.getId(), roleCode, place.tenantId(), place.organizationId(), place.organizationUnitId(), actor);
        return scopedUserService.describeUser(user.getId());
    }

    /** Deactivated users cannot sign in or refresh; an access token already issued lapses at its short expiry. */
    @Transactional
    public ScopedUserResponse updateStatus(String userId, AuthUserStatus status) {
        if (!SETTABLE_STATUSES.contains(status)) {
            throw new BadRequestException("Status can only be set to ACTIVE or INACTIVE");
        }
        AuthenticatedUser actor = CurrentUserContext.getRequiredUser();
        AuthUserEntity user = authUserRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("AuthUser", userId));
        roleGrantPolicy.requireCanManageAccount(actor, userId, heldStaffRoles(userId));

        user.setStatus(status);
        authUserRepository.save(user);
        return scopedUserService.describeUser(userId);
    }

    private List<RoleGrantPolicy.HeldRole> heldStaffRoles(String userId) {
        List<UserRoleEntity> assignments = userRoleRepository.findByUserIdInAndActiveTrue(List.of(userId));
        Map<Long, String> roleCodes = roleRepository.findAllById(
                        assignments.stream().map(UserRoleEntity::getRoleId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(RoleEntity::getId, RoleEntity::getCode, (first, second) -> first));
        return assignments.stream()
                .filter(assignment -> !PlatformRoles.USER.equals(roleCodes.get(assignment.getRoleId())))
                .map(assignment -> new RoleGrantPolicy.HeldRole(
                        roleCodes.get(assignment.getRoleId()),
                        ActiveScope.of(
                                assignment.scopedTenantId(),
                                assignment.scopedOrganizationId(),
                                assignment.scopedOrganizationUnitId())))
                .toList();
    }
}
