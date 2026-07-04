package com.arivoliacademy.auth.infrastructure.persistence.repository;

import com.arivoliacademy.auth.infrastructure.persistence.entity.UserRoleEntity;
import com.arivoliacademy.maan.data.repository.MaanRepository;

import java.util.List;
import java.util.UUID;

public interface UserRoleRepository extends MaanRepository<UserRoleEntity, Long> {

    List<UserRoleEntity> findByUserId(UUID userId);

    boolean existsByUserIdAndRoleId(UUID userId, Long roleId);
}
