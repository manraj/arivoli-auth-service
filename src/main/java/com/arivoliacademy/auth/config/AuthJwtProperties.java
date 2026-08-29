package com.arivoliacademy.auth.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "auth.jwt")
public class AuthJwtProperties {

    private String issuer = "arivoli-academy";
    private String secret;
    private long accessTokenMinutes = 120;
    private long refreshTokenDays = 7;
}
