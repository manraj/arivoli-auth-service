package com.arivoliacademy.auth.api.dto.response;

import com.arivoliacademy.auth.domain.AuthUserStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/** A user as seen from the caller's access level: only role assignments inside that level are listed. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScopedUserResponse {

    private String id;
    private String username;
    private String email;
    private String displayName;
    private AuthUserStatus status;
    private Instant lastLoginAt;
    private Instant createdAt;
    private List<UserScopesResponse.Assignment> assignments;
}
