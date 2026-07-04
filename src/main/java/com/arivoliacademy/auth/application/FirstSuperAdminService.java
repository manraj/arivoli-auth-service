package com.arivoliacademy.auth.application;

import com.arivoliacademy.auth.api.dto.request.SetupSuperAdminRequest;
import com.arivoliacademy.auth.api.dto.response.AuthTokenResponse;
import com.arivoliacademy.auth.api.dto.response.SetupRequiredResponse;
import com.arivoliacademy.auth.domain.AuthUserStatus;
import com.arivoliacademy.auth.infrastructure.persistence.entity.AuthUserEntity;
import com.arivoliacademy.auth.infrastructure.persistence.repository.AuthUserRepository;
import com.arivoliacademy.maan.core.exception.ConflictException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FirstSuperAdminService {

    private final AuthUserRepository authUserRepository;
    private final AuthService authService;
    private final RolePermissionService rolePermissionService;

    @Transactional(readOnly = true)
    public SetupRequiredResponse isSetupRequired() {
        return new SetupRequiredResponse(authUserRepository.count() == 0);
    }

    @Transactional
    public AuthTokenResponse setupSuperAdmin(SetupSuperAdminRequest request) {
        if (authUserRepository.count() > 0) {
            throw new ConflictException("Super admin setup is only allowed when no users exist");
        }

        AuthUserEntity user = authService.createUser(
                request.username(),
                request.email(),
                request.password(),
                request.displayName(),
                AuthUserStatus.ACTIVE,
                true
        );
        rolePermissionService.assignSuperAdminRole(user.getId());
        return authService.buildTokenResponse(user);
    }
}
