package com.arivoliacademy.auth.infrastructure.persistence.repository;

import com.arivoliacademy.auth.infrastructure.persistence.entity.UserRoleEntity;
import com.arivoliacademy.maan.data.repository.MaanRepository;

import java.util.List;
import java.util.Optional;

public interface UserRoleRepository extends MaanRepository<UserRoleEntity, Long> {

    List<UserRoleEntity> findByUserIdAndActiveTrue(String userId);

    List<UserRoleEntity> findByUserId(String userId);

    boolean existsByUserIdAndRoleIdAndTenantIdAndOrganizationIdAndOrganizationUnitId(
            String userId,
            Long roleId,
            String tenantId,
            String organizationId,
            String organizationUnitId
    );

    Optional<UserRoleEntity> findByIdAndUserId(Long id, String userId);
}
