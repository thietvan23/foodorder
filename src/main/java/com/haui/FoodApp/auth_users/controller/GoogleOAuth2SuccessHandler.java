package com.haui.FoodApp.auth_users.controller;

import com.haui.FoodApp.auth_users.dto.LoginResponse;
import com.haui.FoodApp.auth_users.service.AuthService;
import com.haui.FoodApp.response.Response;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@RequiredArgsConstructor
@Slf4j
public class GoogleOAuth2SuccessHandler implements AuthenticationSuccessHandler {

    private final AuthService authService;
    private final GoogleOAuth2Cookie googleOAuth2Cookie;

    @Value("${app.oauth2.frontend-base-url}")
    private String frontendBaseUrl;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {
        String failureStage = "read Google identity";
        try {
            OidcUser googleUser = (OidcUser) authentication.getPrincipal();
            failureStage = "create account and issue JWT";
            Response<LoginResponse> result = authService.loginWithGoogle(googleUser.getEmail(), googleUser.getFullName());
            if (result.getData() == null || result.getData().getToken() == null) {
                throw new IllegalStateException("JWT chưa được tạo sau khi Google xác thực");
            }

            failureStage = "set exchange cookie";
            response.addHeader("Set-Cookie", googleOAuth2Cookie.create(result.getData().getToken()).toString());
            failureStage = "redirect to frontend callback";
            response.sendRedirect(frontendBaseUrl.replaceAll("/+$", "") + "/auth/google/callback");
        } catch (RuntimeException exception) {
            log.warn("Google OAuth2 success handler failed, stage={}, exceptionType={}",
                    failureStage, exception.getClass().getSimpleName());
            response.sendRedirect(frontendBaseUrl.replaceAll("/+$", "") + "/login?googleLogin=failed");
        }
    }

}
