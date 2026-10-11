package com.arivoliacademy.auth.api.controller;

import com.arivoliacademy.auth.api.dto.response.RolePermissionMapResponse;
import com.arivoliacademy.auth.application.RolePermissionService;
import com.arivoliacademy.maan.core.api.ApiResponse;
import com.arivoliacademy.maan.security.annotation.RequireAccess;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Role → permission map for other services. Access tokens carry roles only; services cache this map to evaluate
 * permission checks.
 */
@RestController
@RequestMapping("/v1/role-permissions")
@RequiredArgsConstructor
public class RolePermissionController {

    private final RolePermissionService rolePermissionService;

    @GetMapping
    @RequireAccess(roles = {PlatformRoles.SERVICE, PlatformRoles.SUPER_ADMIN})
    public ApiResponse<RolePermissionMapResponse> map() {
        return ApiResponse.success(new RolePermissionMapResponse(rolePermissionService.rolePermissionMap()));
    }
}
