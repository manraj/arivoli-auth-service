package com.arivoliacademy.auth.api.controller;

import com.arivoliacademy.auth.api.dto.response.GrantableRoleResponse;
import com.arivoliacademy.auth.application.RoleGrantPolicy;
import com.arivoliacademy.maan.core.api.ApiResponse;
import com.arivoliacademy.maan.security.context.CurrentUserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/v1/me/grantable-roles")
@RequiredArgsConstructor
public class GrantableRoleController {

    private final RoleGrantPolicy roleGrantPolicy;

    /** Empty for callers who cannot grant roles at their active level. */
    @GetMapping
    public ApiResponse<List<GrantableRoleResponse>> list() {
        List<GrantableRoleResponse> roles = roleGrantPolicy.grantableRoles(CurrentUserContext.getRequiredUser()).stream()
                .map(role -> new GrantableRoleResponse(role.roleCode(), role.level()))
                .toList();
        return ApiResponse.success(roles);
    }
}
