package com.arivoliacademy.auth.api.controller;

import com.arivoliacademy.auth.api.dto.request.CreateUserRequest;
import com.arivoliacademy.auth.api.dto.request.UpdateUserStatusRequest;
import com.arivoliacademy.auth.api.dto.response.ScopedUserResponse;
import com.arivoliacademy.auth.application.ScopedUserService;
import com.arivoliacademy.auth.application.UserAdministrationService;
import com.arivoliacademy.auth.domain.AuthUserStatus;
import com.arivoliacademy.maan.core.api.ApiResponse;
import com.arivoliacademy.maan.core.api.PageResponse;
import com.arivoliacademy.maan.security.annotation.RequireAccess;
import com.arivoliacademy.maan.security.role.PlatformRoles;
import com.arivoliacademy.maan.web.helper.ApiResponseHelper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/users")
@RequiredArgsConstructor
public class UserDirectoryController {

    private final ScopedUserService scopedUserService;
    private final UserAdministrationService userAdministrationService;

    @GetMapping
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN
            },
            permissions = {"USER_VIEW"}
    )
    public ApiResponse<PageResponse<ScopedUserResponse>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String roleCode,
            @RequestParam(required = false) AuthUserStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.success(scopedUserService.listUsers(search, roleCode, status, page, size));
    }

    @GetMapping("/lookup")
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN
            },
            permissions = {"ROLE_ASSIGN"}
    )
    public ApiResponse<ScopedUserResponse> lookup(@RequestParam String identifier) {
        return ApiResponse.success(scopedUserService.lookupUser(identifier));
    }

    @PostMapping
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN
            },
            permissions = {"USER_CREATE"}
    )
    public ResponseEntity<ApiResponse<ScopedUserResponse>> create(@Valid @RequestBody CreateUserRequest request) {
        return ApiResponseHelper.created(userAdministrationService.createUser(request));
    }

    @PatchMapping("/{userId}/status")
    @RequireAccess(
            roles = {
                    PlatformRoles.SUPER_ADMIN,
                    PlatformRoles.TENANT_ADMIN,
                    PlatformRoles.ORG_ADMIN,
                    PlatformRoles.ORG_UNIT_ADMIN
            },
            permissions = {"USER_UPDATE"}
    )
    public ApiResponse<ScopedUserResponse> updateStatus(
            @PathVariable String userId,
            @Valid @RequestBody UpdateUserStatusRequest request
    ) {
        return ApiResponse.success(userAdministrationService.updateStatus(userId, request.status()));
    }
}
