package com.arivoliacademy.auth.application;

import com.arivoliacademy.auth.config.AuthJwtProperties;
import com.arivoliacademy.auth.infrastructure.persistence.entity.AuthUserEntity;
import com.arivoliacademy.auth.infrastructure.persistence.entity.RefreshTokenEntity;
import com.arivoliacademy.auth.infrastructure.persistence.repository.RefreshTokenRepository;
import com.arivoliacademy.maan.core.exception.BadRequestException;
import com.arivoliacademy.maan.core.exception.UnauthorizedException;
import com.arivoliacademy.maan.security.jwt.JwtClaimsExtractor;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TokenService {

    /** Level of the token's active scope ({@code PLATFORM | TENANT | ORGANIZATION | ORGANIZATION_UNIT}). */
    public static final String CLAIM_SCOPE_LEVEL = "scopeLevel";

    private final AuthJwtProperties properties;
    private final RefreshTokenRepository refreshTokenRepository;

    public String generateAccessToken(AuthUserEntity user, AuthorizationContext context) {
        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(properties.getAccessTokenMinutes() * 60);

        var builder = Jwts.builder()
                .issuer(properties.getIssuer())
                .subject(user.getId())
                .claim(JwtClaimsExtractor.CLAIM_USERNAME, user.getUsername())
                .claim(JwtClaimsExtractor.CLAIM_EMAIL, user.getEmail())
                .claim(JwtClaimsExtractor.CLAIM_DISPLAY_NAME, user.getDisplayName())
                .claim(JwtClaimsExtractor.CLAIM_ROLES, new ArrayList<>(context.roles()))
                .claim(JwtClaimsExtractor.CLAIM_PERMISSIONS, new ArrayList<>(context.permissions()))
                .claim(CLAIM_SCOPE_LEVEL, context.scopeLevel().name())
                .issuedAt(java.util.Date.from(now))
                .expiration(java.util.Date.from(expiry));

        if (context.tenantId() != null) {
            builder.claim(JwtClaimsExtractor.CLAIM_TENANT_ID, context.tenantId());
        }
        if (context.organizationId() != null) {
            builder.claim(JwtClaimsExtractor.CLAIM_ORGANIZATION_ID, context.organizationId());
        }
        if (context.organizationIds() != null && !context.organizationIds().isEmpty()) {
            builder.claim(JwtClaimsExtractor.CLAIM_ORGANIZATION_IDS, new ArrayList<>(context.organizationIds()));
        }
        if (context.organizationUnitId() != null) {
            builder.claim(JwtClaimsExtractor.CLAIM_ORGANIZATION_UNIT_ID, context.organizationUnitId());
        }
        if (context.organizationUnitIds() != null && !context.organizationUnitIds().isEmpty()) {
            builder.claim(JwtClaimsExtractor.CLAIM_ORGANIZATION_UNIT_IDS, new ArrayList<>(context.organizationUnitIds()));
        }

        return builder.signWith(signingKey()).compact();
    }

    /** The refresh token remembers {@code scope} so that refreshing keeps the session in the same scope. */
    @Transactional
    public String generateRefreshToken(AuthUserEntity user, ActiveScope scope) {
        String rawToken = UUID.randomUUID() + "." + UUID.randomUUID();
        RefreshTokenEntity refreshToken = RefreshTokenEntity.builder()
                .userId(user.getId())
                .tokenHash(hashToken(rawToken))
                .expiresAt(Instant.now().plusSeconds(properties.getRefreshTokenDays() * 24 * 60 * 60))
                .revoked(false)
                .createdAt(Instant.now())
                .scopeTenantId(scope.tenantId())
                .scopeOrganizationId(scope.organizationId())
                .scopeOrganizationUnitId(scope.organizationUnitId())
                .build();
        refreshTokenRepository.save(refreshToken);
        return rawToken;
    }

    public ActiveScope scopeOf(RefreshTokenEntity refreshToken) {
        return ActiveScope.of(
                refreshToken.getScopeTenantId(),
                refreshToken.getScopeOrganizationId(),
                refreshToken.getScopeOrganizationUnitId()
        );
    }

    @Transactional(readOnly = true)
    public RefreshTokenEntity validateRefreshToken(String rawToken) {
        RefreshTokenEntity refreshToken = refreshTokenRepository.findByTokenHash(hashToken(rawToken))
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (refreshToken.isRevoked()) {
            throw new UnauthorizedException("Refresh token has been revoked");
        }
        if (refreshToken.getExpiresAt().isBefore(Instant.now())) {
            throw new UnauthorizedException("Refresh token has expired");
        }
        return refreshToken;
    }

    @Transactional
    public void revokeRefreshToken(String rawToken) {
        refreshTokenRepository.findByTokenHash(hashToken(rawToken)).ifPresent(token -> {
            token.setRevoked(true);
            token.setRevokedAt(Instant.now());
            refreshTokenRepository.save(token);
        });
    }

    public long getAccessTokenExpiresInSeconds() {
        return properties.getAccessTokenMinutes() * 60;
    }

    public String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 not available", exception);
        }
    }

    private SecretKey signingKey() {
        String secret = properties.getSecret();
        if (secret == null || secret.isBlank()) {
            throw new BadRequestException("JWT secret is not configured");
        }
        try {
            return Keys.hmacShaKeyFor(Base64.getDecoder().decode(secret));
        } catch (IllegalArgumentException exception) {
            return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        }
    }
}
