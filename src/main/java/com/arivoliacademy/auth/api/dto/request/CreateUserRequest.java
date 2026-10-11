package com.arivoliacademy.auth.api.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** An admin-created account with its first role; the user replaces the temporary password at first sign-in. */
public record CreateUserRequest(
        @NotBlank @Size(max = 100) String username,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 150) String displayName,
        @NotBlank @Size(min = 8, max = 100) String temporaryPassword,
        @NotBlank @Size(max = 50) String roleCode,
        @Size(max = 36) String tenantId,
        @Size(max = 36) String organizationId,
        @Size(max = 36) String organizationUnitId
) {
}
