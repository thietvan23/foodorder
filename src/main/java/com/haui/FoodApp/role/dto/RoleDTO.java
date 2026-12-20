package com.haui.FoodApp.role.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RoleDTO {

    private Long id;

    @NotBlank(message = "Tên vai trò không được để trống")
    @Size(max = 255)
    private String role;
}
