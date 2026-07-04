package com.arivoliacademy.auth.infrastructure.persistence.repository;

import com.arivoliacademy.auth.infrastructure.persistence.entity.RoleEntity;
import com.arivoliacademy.maan.data.repository.MaanRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoleRepository extends MaanRepository<RoleEntity, Long> {

    Optional<RoleEntity> findByCode(String code);

    @Query("""
            SELECT r FROM RoleEntity r
            WHERE r.id IN (
                SELECT ur.roleId FROM UserRoleEntity ur WHERE ur.userId = :userId
            ) AND r.active = true
            """)
    List<RoleEntity> findRolesByUserId(@Param("userId") UUID userId);
}
