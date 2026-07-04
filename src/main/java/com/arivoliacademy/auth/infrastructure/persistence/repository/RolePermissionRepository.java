package com.arivoliacademy.auth.infrastructure.persistence.repository;

import com.arivoliacademy.auth.infrastructure.persistence.entity.RolePermissionEntity;
import com.arivoliacademy.maan.data.repository.MaanRepository;

import java.util.Collection;
import java.util.List;

public interface RolePermissionRepository extends MaanRepository<RolePermissionEntity, Long> {

    List<RolePermissionEntity> findByRoleIdIn(Collection<Long> roleIds);
}
