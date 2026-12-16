package com.portfolio.booking.security;

import java.util.List;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

public final class SecurityTestSupport {

    public static final String ADMIN = "integration-test-admin";

    private SecurityTestSupport() {
    }

    public static void authenticate(String subject) {
        Jwt token = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject(subject)
                .build();
        SecurityContextHolder.getContext()
                .setAuthentication(new JwtAuthenticationToken(token, List.of()));
    }

    public static void clear() {
        SecurityContextHolder.clearContext();
    }
}
