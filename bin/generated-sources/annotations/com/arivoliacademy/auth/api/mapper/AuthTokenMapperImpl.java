package com.arivoliacademy.auth.api.mapper;

import com.arivoliacademy.auth.api.dto.response.AuthTokenResponse;
import com.arivoliacademy.auth.api.dto.response.AuthenticatedUserResponse;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-08-18T20:33:10+0530",
    comments = "version: 1.6.3, compiler: Eclipse JDT (IDE) 3.46.100.v20260624-0231, environment: Java 21.0.11 (Eclipse Adoptium)"
)
@Component
public class AuthTokenMapperImpl implements AuthTokenMapper {

    @Override
    public AuthTokenResponse toResponse(String accessToken, String refreshToken, long expiresIn, AuthenticatedUserResponse user) {
        if ( accessToken == null && refreshToken == null && user == null ) {
            return null;
        }

        AuthTokenResponse.AuthTokenResponseBuilder authTokenResponse = AuthTokenResponse.builder();

        authTokenResponse.accessToken( accessToken );
        authTokenResponse.refreshToken( refreshToken );
        authTokenResponse.expiresIn( expiresIn );
        authTokenResponse.user( user );
        authTokenResponse.tokenType( "Bearer" );

        return authTokenResponse.build();
    }
}
