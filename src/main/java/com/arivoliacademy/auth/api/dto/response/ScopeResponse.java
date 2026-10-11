package com.arivoliacademy.auth.api.dto.response;

import com.arivoliacademy.auth.application.ActiveScope;
import com.arivoliacademy.auth.domain.ScopeLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A point in the hierarchy; null ids mean "not narrowed to that level". */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScopeResponse {

    private ScopeLevel level;
    private String tenantId;
    private String organizationId;
    private String organizationUnitId;

    public static ScopeResponse of(ActiveScope scope) {
        return ScopeResponse.builder()
                .level(scope.level())
                .tenantId(scope.tenantId())
                .organizationId(scope.organizationId())
                .organizationUnitId(scope.organizationUnitId())
                .build();
    }
}
