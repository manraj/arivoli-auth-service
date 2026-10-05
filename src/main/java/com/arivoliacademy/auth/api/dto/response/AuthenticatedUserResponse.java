package com.arivoliacademy.auth.api.dto.response;

import com.arivoliacademy.auth.domain.ScopeLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthenticatedUserResponse {

    private String userId;
    private String username;
    private String email;
    private String displayName;
    private Set<String> roles;
    private Set<String> permissions;
    /** Level of the active scope; {@code tenantId}, {@code organizationId} and {@code organizationUnitId} describe it. */
    private ScopeLevel scopeLevel;
    private String tenantId;
    private String organizationId;
    private Set<String> organizationIds;
    private String organizationUnitId;
    private Set<String> organizationUnitIds;
}
