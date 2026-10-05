package com.arivoliacademy.auth.infrastructure.persistence.repository;

import com.arivoliacademy.auth.infrastructure.persistence.entity.RoleEntity;
import com.arivoliacademy.maan.data.repository.MaanRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RoleRepository extends MaanRepository<RoleEntity, Long> {

    Optional<RoleEntity> findByCode(String code);

    List<RoleEntity> findByIdInAndActiveTrue(Collection<Long> ids);

    @Query("""
            SELECT r FROM RoleEntity r
            WHERE r.id IN (
                SELECT ur.roleId FROM UserRoleEntity ur
                WHERE ur.userId = :userId AND ur.active = true
            ) AND r.active = true
            """)
    List<RoleEntity> findActiveRolesByUserId(@Param("userId") String userId);
}
