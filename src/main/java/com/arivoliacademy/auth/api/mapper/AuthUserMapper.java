package com.arivoliacademy.auth.api.mapper;

import com.arivoliacademy.auth.api.dto.response.AuthenticatedUserResponse;
import com.arivoliacademy.auth.application.AuthorizationContext;
import com.arivoliacademy.auth.infrastructure.persistence.entity.AuthUserEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface AuthUserMapper {

    default AuthenticatedUserResponse toResponse(AuthUserEntity entity, AuthorizationContext context) {
        return AuthenticatedUserResponse.builder()
                .userId(entity.getId().toString())
                .username(entity.getUsername())
                .email(entity.getEmail())
                .displayName(entity.getDisplayName())
                .roles(context.roles())
                .permissions(context.permissions())
                .scopeLevel(context.scopeLevel())
                .tenantId(context.tenantId())
                .organizationId(context.organizationId())
                .organizationIds(context.organizationIds())
                .organizationUnitId(context.organizationUnitId())
                .organizationUnitIds(context.organizationUnitIds())
                .build();
    }
}
