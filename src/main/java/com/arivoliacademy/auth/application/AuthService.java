package com.arivoliacademy.auth.application;

import com.arivoliacademy.auth.api.dto.request.ChangePasswordRequest;
import com.arivoliacademy.auth.api.dto.request.LogoutRequest;
import com.arivoliacademy.auth.api.dto.request.SigninRequest;
import com.arivoliacademy.auth.api.dto.request.SignupRequest;
import com.arivoliacademy.auth.api.dto.request.SwitchScopeRequest;
import com.arivoliacademy.auth.api.dto.request.TokenRefreshRequest;
import com.arivoliacademy.auth.api.dto.response.AuthTokenResponse;
import com.arivoliacademy.auth.api.dto.response.AuthenticatedUserResponse;
import com.arivoliacademy.auth.api.dto.response.ScopeResponse;
import com.arivoliacademy.auth.api.dto.response.UserScopesResponse;
import com.arivoliacademy.auth.api.mapper.AuthTokenMapper;
import com.arivoliacademy.auth.api.mapper.AuthUserMapper;
import com.arivoliacademy.auth.domain.AuthUserStatus;
import com.arivoliacademy.auth.domain.UserIdGenerator;
import com.arivoliacademy.auth.infrastructure.persistence.entity.AuthUserEntity;
import com.arivoliacademy.auth.infrastructure.persistence.entity.RefreshTokenEntity;
import com.arivoliacademy.auth.infrastructure.persistence.repository.AuthUserRepository;
import com.arivoliacademy.maan.core.exception.BadRequestException;
import com.arivoliacademy.maan.core.exception.ConflictException;
import com.arivoliacademy.maan.core.exception.ForbiddenException;
import com.arivoliacademy.maan.core.exception.ResourceNotFoundException;
import com.arivoliacademy.maan.core.exception.UnauthorizedException;
import com.arivoliacademy.maan.security.context.CurrentUserContext;
import com.arivoliacademy.maan.security.model.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {

    public static final String PASSWORD_CHANGE_REQUIRED = "PASSWORD_CHANGE_REQUIRED";

    private static final int MAX_USER_ID_ATTEMPTS = 5;

    private final AuthUserRepository authUserRepository;
    private final PasswordService passwordService;
    private final TokenService tokenService;
    private final RolePermissionService rolePermissionService;
    private final AuthUserMapper authUserMapper;
    private final AuthTokenMapper authTokenMapper;

    @Transactional
    public AuthTokenResponse signup(SignupRequest request) {
        validateUniqueUser(request.username(), request.email());

        AuthUserEntity user = createUser(
                request.username(),
                request.email(),
                request.password(),
                request.displayName(),
                AuthUserStatus.ACTIVE,
                false
        );
        rolePermissionService.assignDefaultUserRole(user.getId());
        return buildTokenResponse(user);
    }

    @Transactional
    public AuthTokenResponse signin(SigninRequest request) {
        AuthUserEntity user = authenticate(request.usernameOrEmail(), request.password());
        if (user.isPasswordChangeRequired()) {
            throw new ForbiddenException("Set a new password to finish signing in", PASSWORD_CHANGE_REQUIRED);
        }
        return completeSignin(user);
    }

    /** Replaces the password using the current one, then signs the user in; this is how a temporary password is retired. */
    @Transactional
    public AuthTokenResponse changePassword(ChangePasswordRequest request) {
        AuthUserEntity user = authenticate(request.usernameOrEmail(), request.currentPassword());
        if (request.newPassword().equals(request.currentPassword())) {
            throw new BadRequestException("Choose a new password that differs from the current one");
        }
        user.setPasswordHash(passwordService.hashPassword(request.newPassword()));
        user.setPasswordChangeRequired(false);
        return completeSignin(user);
    }

    @Transactional
    public AuthTokenResponse refresh(TokenRefreshRequest request) {
        RefreshTokenEntity refreshToken = tokenService.validateRefreshToken(request.refreshToken());
        AuthUserEntity user = authUserRepository.findById(refreshToken.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("AuthUser", refreshToken.getUserId()));

        validateActiveUser(user);

        tokenService.revokeRefreshToken(request.refreshToken());
        return buildTokenResponse(user, tokenService.scopeOf(refreshToken));
    }

    /**
     * Moves the caller's session to another level. The level must sit at or below one of the caller's assignments;
     * whether its tenant / organization / unit ids belong together is checked by the caller (orchestration), which
     * owns the organization hierarchy lookup.
     */
    @Transactional
    public AuthTokenResponse switchScope(SwitchScopeRequest request) {
        AuthenticatedUser currentUser = CurrentUserContext.getRequiredUser();
        String userId = currentUser.userId();
        ActiveScope requested = ActiveScope.of(request.tenantId(), request.organizationId(), request.organizationUnitId());
        if (!requested.isWellFormed()) {
            throw new BadRequestException("An organization needs its tenant and a unit needs its organization");
        }

        RefreshTokenEntity refreshToken = tokenService.validateRefreshToken(request.refreshToken());
        if (!userId.equals(refreshToken.getUserId())) {
            throw new UnauthorizedException("Refresh token does not belong to the signed-in user");
        }
        AuthUserEntity user = authUserRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("AuthUser", currentUser.userId()));
        validateActiveUser(user);
        if (!rolePermissionService.canEnter(userId, requested)) {
            throw new ForbiddenException("You have no role at this level", "SCOPE_NOT_ALLOWED");
        }

        tokenService.revokeRefreshToken(request.refreshToken());
        return buildTokenResponse(user, requested);
    }

    @Transactional
    public void logout(LogoutRequest request) {
        tokenService.revokeRefreshToken(request.refreshToken());
    }

    /** Identity and authorization for the scope carried by the caller's access token. */
    @Transactional(readOnly = true)
    public AuthenticatedUserResponse me() {
        AuthenticatedUser currentUser = CurrentUserContext.getRequiredUser();
        AuthUserEntity user = authUserRepository.findById(currentUser.userId())
                .orElseThrow(() -> new ResourceNotFoundException("AuthUser", currentUser.userId()));
        AuthorizationContext context = rolePermissionService.resolveAuthorizationContext(
                user.getId(), scopeOf(currentUser));
        return authUserMapper.toResponse(user, context);
    }

    @Transactional(readOnly = true)
    public UserScopesResponse myScopes() {
        AuthenticatedUser currentUser = CurrentUserContext.getRequiredUser();
        AuthorizationContext context = rolePermissionService.resolveAuthorizationContext(
                currentUser.userId(), scopeOf(currentUser));
        List<UserScopesResponse.Assignment> assignments = context.assignments().stream()
                .map(view -> UserScopesResponse.Assignment.builder()
                        .assignmentId(view.assignmentId())
                        .roleCode(view.roleCode())
                        .scope(toScopeResponse(view.scope()))
                        .build())
                .toList();
        return UserScopesResponse.builder()
                .active(toScopeResponse(context.scope()))
                .assignments(assignments)
                .build();
    }

    @Transactional
    public AuthUserEntity createUser(
            String username,
            String email,
            String password,
            String displayName,
            AuthUserStatus status,
            boolean emailVerified
    ) {
        AuthUserEntity user = AuthUserEntity.builder()
                .id(newUserId())
                .username(username.trim())
                .email(email.trim().toLowerCase())
                .passwordHash(passwordService.hashPassword(password))
                .displayName(displayName.trim())
                .status(status)
                .emailVerified(emailVerified)
                .firstLogin(true)
                .build();
        return authUserRepository.save(user);
    }

    /** Tokens for the user's default scope. */
    public AuthTokenResponse buildTokenResponse(AuthUserEntity user) {
        return buildTokenResponse(user, null);
    }

    /** Tokens for {@code requestedScope}, or the default scope when the user can no longer enter it. */
    public AuthTokenResponse buildTokenResponse(AuthUserEntity user, ActiveScope requestedScope) {
        AuthorizationContext context = rolePermissionService.resolveAuthorizationContext(user.getId(), requestedScope);
        String accessToken = tokenService.generateAccessToken(user, context);
        String refreshToken = tokenService.generateRefreshToken(user, context.scope());
        return authTokenMapper.toResponse(
                accessToken,
                refreshToken,
                tokenService.getAccessTokenExpiresInSeconds(),
                authUserMapper.toResponse(user, context)
        );
    }

    /** 60 random bits make a clash practically impossible; the check and the primary key cover the rest. */
    private String newUserId() {
        for (int attempt = 0; attempt < MAX_USER_ID_ATTEMPTS; attempt++) {
            String candidate = UserIdGenerator.next();
            if (!authUserRepository.existsById(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not generate a unique user id");
    }

    private AuthUserEntity authenticate(String usernameOrEmail, String password) {
        String loginIdentifier = normalizeLoginIdentifier(usernameOrEmail);
        AuthUserEntity user = authUserRepository.findByUsernameOrEmail(loginIdentifier)
                .orElseThrow(() -> new UnauthorizedException("Invalid username/email or password"));

        validateActiveUser(user);

        if (!passwordService.matches(password, user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid username/email or password");
        }
        return user;
    }

    private AuthTokenResponse completeSignin(AuthUserEntity user) {
        user.setLastLoginAt(Instant.now());
        user.setFirstLogin(false);
        authUserRepository.save(user);
        return buildTokenResponse(user);
    }

    void validateUniqueUser(String username, String email) {
        if (authUserRepository.existsByUsername(username.trim())) {
            throw new ConflictException("Username is already taken");
        }
        if (authUserRepository.existsByEmail(email.trim().toLowerCase())) {
            throw new ConflictException("Email is already registered");
        }
    }

    private void validateActiveUser(AuthUserEntity user) {
        if (user.getStatus() == AuthUserStatus.INACTIVE) {
            throw new UnauthorizedException("User account is inactive");
        }
        if (user.getStatus() == AuthUserStatus.LOCKED) {
            throw new UnauthorizedException("User account is locked");
        }
        if (user.getStatus() != AuthUserStatus.ACTIVE) {
            throw new BadRequestException("User account is not active");
        }
    }

    private String normalizeLoginIdentifier(String usernameOrEmail) {
        String trimmed = usernameOrEmail.trim();
        if (trimmed.contains("@")) {
            return trimmed.toLowerCase();
        }
        return trimmed;
    }

    private static ActiveScope scopeOf(AuthenticatedUser user) {
        return ActiveScope.of(user.tenantId(), user.organizationId(), user.organizationUnitId());
    }

    private static ScopeResponse toScopeResponse(ActiveScope scope) {
        return ScopeResponse.of(scope);
    }
}
