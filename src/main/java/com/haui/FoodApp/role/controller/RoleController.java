package com.haui.FoodApp.role.controller;

import com.haui.FoodApp.response.Response;
import com.haui.FoodApp.role.dto.RoleDTO;
import com.haui.FoodApp.role.service.RoleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/roles")
@PreAuthorize("hasAuthority('ADMIN')")
@SecurityRequirement(name = "bearerAuth")
public class RoleController {

    private final RoleService roleService;

    @GetMapping
    @Operation(summary = "UC07 • Xem danh sách vai trò (ADMIN)")
    public ResponseEntity<Response<List<RoleDTO>>> getAllRoles() {
        return ResponseEntity.ok(
                roleService.getAllRoles()
        );
    }

    @PostMapping
    @Operation(summary = "UC07 • Thêm vai trò (ADMIN)")
    @ApiResponse(responseCode = "201", description = "Thêm vai trò thành công", useReturnTypeSchema = true)
    public ResponseEntity<Response<RoleDTO>> createRole(@Valid @RequestBody RoleDTO roleDTO) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(roleService.createRole(roleDTO));
    }

    @PutMapping
    @Operation(summary = "UC07 • Đổi tên vai trò theo ID trong body (ADMIN)")
    public ResponseEntity<Response<RoleDTO>> updateRole(@Valid @RequestBody RoleDTO roleDTO) {
        return ResponseEntity.ok(
                roleService.updateRole(roleDTO)
        );
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "UC07 • Xóa vai trò chưa sử dụng (ADMIN)")
    public ResponseEntity<Response<Void>> deleteRole(@PathVariable Long id) {
        return ResponseEntity.ok(
                roleService.deleteRole(id)
        );
    }
}
