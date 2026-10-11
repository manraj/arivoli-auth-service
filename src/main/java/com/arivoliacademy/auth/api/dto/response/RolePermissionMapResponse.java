package com.arivoliacademy.auth.api.dto.response;

import java.util.List;
import java.util.Map;

/** Permission codes granted by each active role, keyed by role code. */
public record RolePermissionMapResponse(Map<String, List<String>> roles) {
}
