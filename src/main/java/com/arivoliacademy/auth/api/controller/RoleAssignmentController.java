package com.arivoliacademy.auth.api.controller;

import com.arivoliacademy.auth.api.dto.request.AssignRoleRequest;
import com.arivoliacademy.auth.api.dto.response.RoleAssignmentResponse;
import com.arivoliacademy.auth.application.RolePermissionService;
import com.arivoliacademy.auth.application.ScopedUserService;
import com.arivoliacademy.auth.infrastructure.persistence.entity.RoleEntity;
import com.arivoliacademy.auth.infrastructure.persistence.entity.UserRoleEntity;
import com.arivoliacademy.auth.infrastructure.persistence.repository.RoleRepository;
import com.arivoliacademy.maan.core.api.ApiResponse;
import com.arivoliacademy.maan.core.exception.ResourceNotFoundException;
import com.arivoliacademy.maan.security.annotation.RequireAccess;
import com.arivoliacademy.maan.security.context.CurrentUserContext;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import com.arivoliacademy.maan.web.helper.ApiResponseHelper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/v1/users/{userId}/role-assignments")
@RequiredArgsConstructor
public class RoleAssignmentController {

    private final RolePermissionService rolePermissionService;
    private final ScopedUserService scopedUserService;
    private final RoleRepository roleRepository;

    @GetMapping
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN
            },
            permissions = {"ROLE_VIEW"}
    )
    public ApiResponse<List<RoleAssignmentResponse>> list(@PathVariable String userId) {
        List<RoleAssignmentResponse> items = scopedUserService.visibleAssignments(userId).stream()
                .map(this::toResponse)
                .toList();
        return ApiResponse.success(items);
    }

    @PostMapping
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN
            },
            permissions = {"ROLE_ASSIGN"}
    )
    public ResponseEntity<ApiResponse<RoleAssignmentResponse>> assign(
            @PathVariable String userId,
            @Valid @RequestBody AssignRoleRequest request
    ) {
        UserRoleEntity saved = rolePermissionService.assignRole(
                userId,
                request.getRoleCode(),
                request.getTenantId(),
                request.getOrganizationId(),
                request.getOrganizationUnitId(),
                CurrentUserContext.getRequiredUser()
        );
        return ApiResponseHelper.created(toResponse(saved));
    }

    @DeleteMapping("/{assignmentId}")
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN
            },
            permissions = {"ROLE_ASSIGN"}
    )
    public ApiResponse<Void> deactivate(@PathVariable String userId, @PathVariable Long assignmentId) {
        rolePermissionService.deactivateAssignment(assignmentId, userId, CurrentUserContext.getRequiredUser());
        return ApiResponse.success("Role assignment deactivated", null);
    }

    private RoleAssignmentResponse toResponse(UserRoleEntity entity) {
        RoleEntity role = roleRepository.findById(entity.getRoleId())
                .orElseThrow(() -> new ResourceNotFoundException("Role", String.valueOf(entity.getRoleId())));
        return RoleAssignmentResponse.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .roleCode(role.getCode())
                .tenantId(entity.scopedTenantId())
                .organizationId(entity.scopedOrganizationId())
                .organizationUnitId(entity.scopedOrganizationUnitId())
                .active(entity.isActive())
                .build();
    }
}
