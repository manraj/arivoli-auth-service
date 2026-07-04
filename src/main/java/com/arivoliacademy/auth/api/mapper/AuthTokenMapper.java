package com.arivoliacademy.auth.api.mapper;

import com.arivoliacademy.auth.api.dto.response.AuthTokenResponse;
import com.arivoliacademy.auth.api.dto.response.AuthenticatedUserResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface AuthTokenMapper {

    @Mapping(target = "tokenType", constant = "Bearer")
    AuthTokenResponse toResponse(
            String accessToken,
            String refreshToken,
            long expiresIn,
            AuthenticatedUserResponse user
    );
}
