package com.arivoliacademy.auth.infrastructure.persistence.repository;

import com.arivoliacademy.auth.infrastructure.persistence.entity.RolePermissionEntity;
import com.arivoliacademy.maan.data.repository.MaanRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface RolePermissionRepository extends MaanRepository<RolePermissionEntity, Long> {

    List<RolePermissionEntity> findByRoleIdIn(Collection<Long> roleIds);

    /** Every active role with each of its active permissions, one row per pair. */
    @Query("""
            SELECT r.code AS roleCode, p.code AS permissionCode
            FROM RolePermissionEntity rp, RoleEntity r, PermissionEntity p
            WHERE rp.roleId = r.id AND rp.permissionId = p.id AND r.active = true AND p.active = true
            """)
    List<RolePermissionCode> findActiveRolePermissionCodes();

    @Query("""
            SELECT DISTINCT p.code
            FROM RolePermissionEntity rp, RoleEntity r, PermissionEntity p
            WHERE rp.roleId = r.id AND rp.permissionId = p.id AND r.active = true AND p.active = true
              AND r.code IN :roleCodes
            """)
    List<String> findActivePermissionCodesByRoleCodes(@Param("roleCodes") Collection<String> roleCodes);

    interface RolePermissionCode {
        String getRoleCode();

        String getPermissionCode();
    }
}
