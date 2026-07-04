package com.arivoliacademy.auth.application;

import com.arivoliacademy.auth.infrastructure.persistence.entity.PermissionEntity;
import com.arivoliacademy.auth.infrastructure.persistence.entity.RoleEntity;
import com.arivoliacademy.auth.infrastructure.persistence.entity.UserRoleEntity;
import com.arivoliacademy.auth.infrastructure.persistence.repository.PermissionRepository;
import com.arivoliacademy.auth.infrastructure.persistence.repository.RoleRepository;
import com.arivoliacademy.auth.infrastructure.persistence.repository.UserRoleRepository;
import com.arivoliacademy.maan.core.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RolePermissionService {

    public static final String ROLE_USER = "USER";
    public static final String ROLE_SUPER_ADMIN = "SUPER_ADMIN";

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserRoleRepository userRoleRepository;

    @Transactional(readOnly = true)
    public List<RoleEntity> getRolesForUser(UUID userId) {
        return roleRepository.findRolesByUserId(userId);
    }

    @Transactional(readOnly = true)
    public List<PermissionEntity> getPermissionsForUser(UUID userId) {
        return permissionRepository.findPermissionsByUserId(userId);
    }

    @Transactional
    public void assignDefaultUserRole(UUID userId) {
        assignRole(userId, ROLE_USER);
    }

    @Transactional
    public void assignSuperAdminRole(UUID userId) {
        assignRole(userId, ROLE_SUPER_ADMIN);
    }

    private void assignRole(UUID userId, String roleCode) {
        RoleEntity role = roleRepository.findByCode(roleCode)
                .orElseThrow(() -> new ResourceNotFoundException("Role", roleCode));

        if (userRoleRepository.existsByUserIdAndRoleId(userId, role.getId())) {
            return;
        }

        UserRoleEntity userRole = UserRoleEntity.builder()
                .userId(userId)
                .roleId(role.getId())
                .build();
        userRoleRepository.save(userRole);
    }
}
