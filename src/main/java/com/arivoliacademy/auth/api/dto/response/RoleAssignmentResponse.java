package com.arivoliacademy.auth.api.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoleAssignmentResponse {

    private Long id;
    private String userId;
    private String roleCode;
    private String tenantId;
    private String organizationId;
    private String organizationUnitId;
    private boolean active;
}
