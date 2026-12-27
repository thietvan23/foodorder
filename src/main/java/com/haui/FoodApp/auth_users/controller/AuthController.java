package com.haui.FoodApp.auth_users.controller;

import com.haui.FoodApp.auth_users.dto.LoginRequest;
import com.haui.FoodApp.auth_users.dto.LoginResponse;
import com.haui.FoodApp.auth_users.dto.RegisterRequest;
import com.haui.FoodApp.auth_users.dto.UserDTO;
import com.haui.FoodApp.auth_users.service.AuthService;
import com.haui.FoodApp.response.Response;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    @Value("${app.oauth2.cookie-secure:true}")
    private boolean cookieSecure;

    @PostMapping("/register")
    @Operation(summary = "UC01 • Đăng ký tài khoản USER (công khai)")
    @ApiResponse(responseCode = "201", description = "Đăng ký thành công", useReturnTypeSchema = true)
    public ResponseEntity<Response<UserDTO>> register(
            @Valid @RequestBody RegisterRequest registerRequest) {

        Response<UserDTO> response = authService.register(registerRequest);

        return ResponseEntity
                .status(response.getStatusCode())
                .body(response);
    }

    @PostMapping("/login")
    @Operation(summary = "UC02 • Đăng nhập nhận JWT (công khai)")
    public ResponseEntity<Response<LoginResponse>> login(
            @Valid @RequestBody LoginRequest loginRequest) {

        return ResponseEntity.ok(
                authService.login(loginRequest)
        );
    }

    @PostMapping(value = "/google/exchange", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Đổi cookie Google ngắn hạn lấy JWT của website")
    public ResponseEntity<Response<LoginResponse>> exchangeGoogleLogin(
            @CookieValue(name = GoogleOAuth2Cookie.NAME, required = false) String exchangeToken,
            HttpServletResponse servletResponse) {
        try {
            if (exchangeToken == null || exchangeToken.isBlank()) {
                throw new BadCredentialsException("Phiên đăng nhập Google không hợp lệ");
            }
            return ResponseEntity.ok(authService.exchangeGoogleLogin(exchangeToken));
        } finally {
            ResponseCookie expiredCookie = ResponseCookie.from(GoogleOAuth2Cookie.NAME, "")
                    .httpOnly(true)
                    .secure(cookieSecure)
                    .sameSite(cookieSecure ? "None" : "Lax")
                    .path("/api/auth/google/exchange")
                    .maxAge(java.time.Duration.ZERO)
                    .build();
            servletResponse.addHeader("Set-Cookie", expiredCookie.toString());
        }
    }
}
