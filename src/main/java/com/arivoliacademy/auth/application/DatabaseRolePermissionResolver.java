package com.arivoliacademy.auth.application;

import com.arivoliacademy.auth.infrastructure.persistence.repository.RolePermissionRepository;
import com.arivoliacademy.maan.security.permission.RolePermissionResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;

/** Auth-service owns the role → permission data, so it resolves permissions straight from its database. */
@Component
@RequiredArgsConstructor
public class DatabaseRolePermissionResolver implements RolePermissionResolver {

    private final RolePermissionRepository rolePermissionRepository;

    @Override
    public Set<String> permissionsFor(Set<String> roles) {
        if (roles == null || roles.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(rolePermissionRepository.findActivePermissionCodesByRoleCodes(roles));
    }
}
