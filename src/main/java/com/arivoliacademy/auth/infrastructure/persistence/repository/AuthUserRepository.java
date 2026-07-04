package com.arivoliacademy.auth.infrastructure.persistence.repository;

import com.arivoliacademy.auth.infrastructure.persistence.entity.AuthUserEntity;
import com.arivoliacademy.maan.data.repository.MaanRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface AuthUserRepository extends MaanRepository<AuthUserEntity, UUID> {

    Optional<AuthUserEntity> findByEmail(String email);

    Optional<AuthUserEntity> findByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByUsername(String username);

    @Query("SELECT u FROM AuthUserEntity u WHERE u.email = :value OR u.username = :value")
    Optional<AuthUserEntity> findByUsernameOrEmail(@Param("value") String usernameOrEmail);
}
