package com.arivoliacademy.auth.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SigninRequest(
        @NotBlank @Size(max = 255) String usernameOrEmail,
        @NotBlank @Size(max = 100) String password
) {
}
