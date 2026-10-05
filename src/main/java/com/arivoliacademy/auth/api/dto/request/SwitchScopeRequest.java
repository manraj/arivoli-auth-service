package com.arivoliacademy.auth.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Blank ids mean "not at that level": all blank is the platform level. */
public record SwitchScopeRequest(
        @Size(max = 36) String tenantId,
        @Size(max = 36) String organizationId,
        @Size(max = 36) String organizationUnitId,
        @NotBlank String refreshToken
) {
}
