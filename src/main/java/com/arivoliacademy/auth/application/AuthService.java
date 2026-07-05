package com.arivoliacademy.auth.application;

import com.arivoliacademy.auth.api.dto.request.LogoutRequest;
import com.arivoliacademy.auth.api.dto.request.SigninRequest;
import com.arivoliacademy.auth.api.dto.request.SignupRequest;
import com.arivoliacademy.auth.api.dto.request.TokenRefreshRequest;
import com.arivoliacademy.auth.api.dto.response.AuthTokenResponse;
import com.arivoliacademy.auth.api.dto.response.AuthenticatedUserResponse;
import com.arivoliacademy.auth.api.mapper.AuthTokenMapper;
import com.arivoliacademy.auth.api.mapper.AuthUserMapper;
import com.arivoliacademy.auth.domain.AuthUserStatus;
import com.arivoliacademy.auth.infrastructure.persistence.entity.AuthUserEntity;
import com.arivoliacademy.auth.infrastructure.persistence.entity.RefreshTokenEntity;
import com.arivoliacademy.auth.infrastructure.persistence.repository.AuthUserRepository;
import com.arivoliacademy.maan.core.exception.BadRequestException;
import com.arivoliacademy.maan.core.exception.ConflictException;
import com.arivoliacademy.maan.core.exception.ResourceNotFoundException;
import com.arivoliacademy.maan.core.exception.UnauthorizedException;
import com.arivoliacademy.maan.security.context.CurrentUserContext;
import com.arivoliacademy.maan.security.model.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuthService {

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
        String loginIdentifier = normalizeLoginIdentifier(request.usernameOrEmail());
        AuthUserEntity user = authUserRepository.findByUsernameOrEmail(loginIdentifier)
                .orElseThrow(() -> new UnauthorizedException("Invalid username/email or password"));

        validateActiveUser(user);

        if (!passwordService.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid username/email or password");
        }

        user.setLastLoginAt(Instant.now());
        user.setFirstLogin(false);
        authUserRepository.save(user);

        return buildTokenResponse(user);
    }

    @Transactional
    public AuthTokenResponse refresh(TokenRefreshRequest request) {
        RefreshTokenEntity refreshToken = tokenService.validateRefreshToken(request.refreshToken());
        AuthUserEntity user = authUserRepository.findById(refreshToken.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("AuthUser", refreshToken.getUserId()));

        validateActiveUser(user);

        tokenService.revokeRefreshToken(request.refreshToken());
        return buildTokenResponse(user);
    }

    @Transactional
    public void logout(LogoutRequest request) {
        tokenService.revokeRefreshToken(request.refreshToken());
    }

    @Transactional(readOnly = true)
    public AuthenticatedUserResponse me() {
        AuthenticatedUser currentUser = CurrentUserContext.getRequiredUser();
        AuthUserEntity user = authUserRepository.findById(UUID.fromString(currentUser.userId()))
                .orElseThrow(() -> new ResourceNotFoundException("AuthUser", currentUser.userId()));
        return toUserResponse(user);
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

    public AuthTokenResponse buildTokenResponse(AuthUserEntity user) {
        String accessToken = tokenService.generateAccessToken(user);
        String refreshToken = tokenService.generateRefreshToken(user);
        return authTokenMapper.toResponse(
                accessToken,
                refreshToken,
                tokenService.getAccessTokenExpiresInSeconds(),
                toUserResponse(user)
        );
    }

    private void validateUniqueUser(String username, String email) {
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

    private AuthenticatedUserResponse toUserResponse(AuthUserEntity user) {
        Set<String> roles = rolePermissionService.getRolesForUser(user.getId()).stream()
                .map(role -> role.getCode())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<String> permissions = rolePermissionService.getPermissionsForUser(user.getId()).stream()
                .map(permission -> permission.getCode())
                .collect(Collectors.toCollection(LinkedHashSet::new));

        return authUserMapper.toResponse(user, roles, permissions);
    }
}
