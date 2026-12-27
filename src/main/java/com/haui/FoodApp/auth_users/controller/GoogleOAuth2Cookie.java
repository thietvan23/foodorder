package com.haui.FoodApp.auth_users.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class GoogleOAuth2Cookie {

    public static final String NAME = "khaddo_google_exchange";
    private static final String PATH = "/api/auth/google/exchange";

    @Value("${app.oauth2.cookie-secure:true}")
    private boolean secure;

    public ResponseCookie create(String token) {
        return ResponseCookie.from(NAME, token)
                .httpOnly(true)
                .secure(secure)
                .sameSite(secure ? "None" : "Lax")
                .path(PATH)
                .maxAge(Duration.ofSeconds(90))
                .build();
    }

    public ResponseCookie expire() {
        return ResponseCookie.from(NAME, "")
                .httpOnly(true)
                .secure(secure)
                .sameSite(secure ? "None" : "Lax")
                .path(PATH)
                .maxAge(Duration.ZERO)
                .build();
    }
}
