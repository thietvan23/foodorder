package com.haui.FoodApp.auth_users.controller;

import com.haui.FoodApp.auth_users.dto.UpdateUserRequest;
import com.haui.FoodApp.auth_users.dto.UserDTO;
import com.haui.FoodApp.auth_users.service.UserService;
import com.haui.FoodApp.response.Response;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users")
@SecurityRequirement(name = "bearerAuth")
public class UserController {

    private final UserService userService;

    @GetMapping("/account")
    @Operation(summary = "UC03 • Xem thông tin tài khoản đã đăng nhập")
    public ResponseEntity<Response<UserDTO>> getCurrentUser() {
        return ResponseEntity.ok(
                userService.getCurrentUser()
        );
    }

    @PutMapping(value = "/update", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "UC04 • Cập nhật hồ sơ và ảnh đại diện của mình")
    public ResponseEntity<Response<UserDTO>> updateUser(
            @Valid @ModelAttribute UpdateUserRequest updateUserRequest,
            @RequestPart(value = "imageFile", required = false) MultipartFile imageFile) {

        return ResponseEntity.ok(
                userService.updateUser(updateUserRequest, imageFile)
        );
    }

    @DeleteMapping("/deactivate")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "UC05 • Vô hiệu hóa tài khoản của mình")
    public ResponseEntity<Response<Void>> deactivateUser() {
        return ResponseEntity.ok(
                userService.deactivateUser()
        );
    }

    @GetMapping("/all")
    @PreAuthorize("hasAuthority('ADMIN')")
    @Operation(summary = "UC06 • Xem toàn bộ tài khoản (ADMIN)")
    public ResponseEntity<Response<List<UserDTO>>> getAllUsers() {
        return ResponseEntity.ok(
                userService.getAllUsers()
        );
    }
}
