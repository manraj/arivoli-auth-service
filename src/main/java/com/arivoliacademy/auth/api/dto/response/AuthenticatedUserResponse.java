package com.arivoliacademy.auth.api.dto.response;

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
}
