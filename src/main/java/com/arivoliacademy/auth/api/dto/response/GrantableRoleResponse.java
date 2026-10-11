package com.arivoliacademy.auth.api.dto.response;

import com.arivoliacademy.auth.domain.ScopeLevel;

/** A role the caller may grant, and the level it is held at. */
public record GrantableRoleResponse(String roleCode, ScopeLevel level) {
}
