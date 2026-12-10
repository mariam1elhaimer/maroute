package com.exemple.maroute.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.jwt")
@Validated
public record JwtProperties(@NotBlank @Size(min = 32) String secret, @Positive long expirationMs,
                            @Positive long refreshExpirationMs) {
}
