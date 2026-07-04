package com.arivoliacademy.auth.infrastructure.persistence.repository;

import com.arivoliacademy.auth.infrastructure.persistence.entity.RefreshTokenEntity;
import com.arivoliacademy.maan.data.repository.MaanRepository;

import java.util.Optional;

public interface RefreshTokenRepository extends MaanRepository<RefreshTokenEntity, Long> {

    Optional<RefreshTokenEntity> findByTokenHash(String tokenHash);
}
