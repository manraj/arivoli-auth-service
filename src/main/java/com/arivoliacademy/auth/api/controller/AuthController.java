package com.arivoliacademy.auth.api.controller;

import com.arivoliacademy.auth.api.dto.request.ChangePasswordRequest;
import com.arivoliacademy.auth.api.dto.request.LogoutRequest;
import com.arivoliacademy.auth.api.dto.request.SetupSuperAdminRequest;
import com.arivoliacademy.auth.api.dto.request.SigninRequest;
import com.arivoliacademy.auth.api.dto.request.SignupRequest;
import com.arivoliacademy.auth.api.dto.request.SwitchScopeRequest;
import com.arivoliacademy.auth.api.dto.request.TokenRefreshRequest;
import com.arivoliacademy.auth.api.dto.response.AuthTokenResponse;
import com.arivoliacademy.auth.api.dto.response.AuthenticatedUserResponse;
import com.arivoliacademy.auth.api.dto.response.SetupRequiredResponse;
import com.arivoliacademy.auth.api.dto.response.UserScopesResponse;
import com.arivoliacademy.auth.application.AuthService;
import com.arivoliacademy.auth.application.FirstSuperAdminService;
import com.arivoliacademy.maan.core.api.ApiResponse;
import com.arivoliacademy.maan.web.helper.ApiResponseHelper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final FirstSuperAdminService firstSuperAdminService;

    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> signup(@Valid @RequestBody SignupRequest request) {
        return ApiResponseHelper.created(authService.signup(request));
    }

    @PostMapping("/signin")
    public ApiResponse<AuthTokenResponse> signin(@Valid @RequestBody SigninRequest request) {
        return ApiResponse.success("Signed in successfully", authService.signin(request));
    }

    @PostMapping("/password/change")
    public ApiResponse<AuthTokenResponse> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        return ApiResponse.success("Password changed successfully", authService.changePassword(request));
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthTokenResponse> refresh(@Valid @RequestBody TokenRefreshRequest request) {
        return ApiResponse.success("Token refreshed successfully", authService.refresh(request));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@Valid @RequestBody LogoutRequest request) {
        authService.logout(request);
        return ApiResponse.success("Logged out successfully", null);
    }

    @GetMapping("/me")
    public ApiResponse<AuthenticatedUserResponse> me() {
        return ApiResponse.success(authService.me());
    }

    @GetMapping("/me/scopes")
    public ApiResponse<UserScopesResponse> myScopes() {
        return ApiResponse.success(authService.myScopes());
    }

    @PostMapping("/me/scope")
    public ApiResponse<AuthTokenResponse> switchScope(@Valid @RequestBody SwitchScopeRequest request) {
        return ApiResponse.success("Access level switched", authService.switchScope(request));
    }

    @GetMapping("/setup-required")
    public ApiResponse<SetupRequiredResponse> setupRequired() {
        return ApiResponse.success(firstSuperAdminService.isSetupRequired());
    }

    @PostMapping("/setup-superadmin")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> setupSuperAdmin(
            @Valid @RequestBody SetupSuperAdminRequest request
    ) {
        return ApiResponseHelper.created(firstSuperAdminService.setupSuperAdmin(request));
    }
}
