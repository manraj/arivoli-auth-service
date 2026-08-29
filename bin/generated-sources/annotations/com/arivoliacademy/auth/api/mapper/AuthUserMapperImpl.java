package com.arivoliacademy.auth.api.mapper;

import com.arivoliacademy.auth.api.dto.response.AuthenticatedUserResponse;
import com.arivoliacademy.auth.infrastructure.persistence.entity.AuthUserEntity;
import java.util.LinkedHashSet;
import java.util.Set;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-08-18T20:33:10+0530",
    comments = "version: 1.6.3, compiler: Eclipse JDT (IDE) 3.46.100.v20260624-0231, environment: Java 21.0.11 (Eclipse Adoptium)"
)
@Component
public class AuthUserMapperImpl implements AuthUserMapper {

    @Override
    public AuthenticatedUserResponse toResponse(AuthUserEntity entity, Set<String> roles, Set<String> permissions) {
        if ( entity == null && roles == null && permissions == null ) {
            return null;
        }

        AuthenticatedUserResponse.AuthenticatedUserResponseBuilder authenticatedUserResponse = AuthenticatedUserResponse.builder();

        if ( entity != null ) {
            authenticatedUserResponse.displayName( entity.getDisplayName() );
            authenticatedUserResponse.email( entity.getEmail() );
            authenticatedUserResponse.username( entity.getUsername() );
        }
        Set<String> set1 = roles;
        if ( set1 != null ) {
            authenticatedUserResponse.roles( new LinkedHashSet<String>( set1 ) );
        }
        Set<String> set = permissions;
        if ( set != null ) {
            authenticatedUserResponse.permissions( new LinkedHashSet<String>( set ) );
        }
        authenticatedUserResponse.userId( entity.getId().toString() );

        return authenticatedUserResponse.build();
    }
}
