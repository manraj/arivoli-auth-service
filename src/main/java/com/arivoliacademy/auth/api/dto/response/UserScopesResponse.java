package com.arivoliacademy.auth.api.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** The session's active scope and every active role assignment of the user, each with its scope. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserScopesResponse {

    private ScopeResponse active;
    private List<Assignment> assignments;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Assignment {

        private Long assignmentId;
        private String roleCode;
        private ScopeResponse scope;
    }
}
