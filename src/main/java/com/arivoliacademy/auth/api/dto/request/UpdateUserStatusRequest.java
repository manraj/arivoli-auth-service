package com.arivoliacademy.auth.api.dto.request;

import com.arivoliacademy.auth.domain.AuthUserStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateUserStatusRequest(@NotNull AuthUserStatus status) {
}
