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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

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
}
