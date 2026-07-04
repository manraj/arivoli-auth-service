package com.arivoliacademy.auth.api.mapper;

import com.arivoliacademy.auth.api.dto.response.AuthenticatedUserResponse;
import com.arivoliacademy.auth.infrastructure.persistence.entity.AuthUserEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.Set;

@Mapper(componentModel = "spring")
public interface AuthUserMapper {

    @Mapping(target = "userId", expression = "java(entity.getId().toString())")
    AuthenticatedUserResponse toResponse(AuthUserEntity entity, Set<String> roles, Set<String> permissions);
}
