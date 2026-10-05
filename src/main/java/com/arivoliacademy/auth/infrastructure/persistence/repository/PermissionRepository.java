package com.arivoliacademy.auth.infrastructure.persistence.repository;

import com.arivoliacademy.auth.infrastructure.persistence.entity.PermissionEntity;
import com.arivoliacademy.maan.data.repository.MaanRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PermissionRepository extends MaanRepository<PermissionEntity, Long> {

    Optional<PermissionEntity> findByCode(String code);

    @Query("""
            SELECT DISTINCT p FROM PermissionEntity p
            WHERE p.id IN (
                SELECT rp.permissionId FROM RolePermissionEntity rp
                WHERE rp.roleId IN :roleIds
            ) AND p.active = true
            """)
    List<PermissionEntity> findPermissionsByRoleIds(@Param("roleIds") Collection<Long> roleIds);

    @Query("""
            SELECT DISTINCT p FROM PermissionEntity p
            WHERE p.id IN (
                SELECT rp.permissionId FROM RolePermissionEntity rp
                WHERE rp.roleId IN (
                    SELECT ur.roleId FROM UserRoleEntity ur
                    WHERE ur.userId = :userId AND ur.active = true
                )
            ) AND p.active = true
            """)
    List<PermissionEntity> findActivePermissionsByUserId(@Param("userId") String userId);
}
