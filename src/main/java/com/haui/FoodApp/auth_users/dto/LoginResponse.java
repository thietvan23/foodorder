package com.haui.FoodApp.auth_users.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;
import lombok.ToString;

@Data
@Builder
public class LoginResponse {

    @ToString.Exclude
    private String token;

    private String tokenType;

    @Schema(description = "Thời hạn của JWT tính bằng giây")
    private Long expiresIn;

    private UserDTO user;
}
