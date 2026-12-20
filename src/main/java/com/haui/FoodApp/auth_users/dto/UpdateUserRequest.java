package com.haui.FoodApp.auth_users.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

@Data
public class UpdateUserRequest {

    @Size(max = 255)
    @Pattern(regexp = "(?sU).*\\S.*", message = "Họ tên không được để trống")
    private String name;

    @Email(message = "Email không hợp lệ")
    @Size(min = 1, max = 255)
    private String email;

    @Size(max = 255)
    @Pattern(regexp = "(?sU).*\\S.*", message = "Số điện thoại không được để trống")
    private String phoneNumber;

    @Size(max = 255)
    @Pattern(regexp = "(?sU).*\\S.*", message = "Địa chỉ không được để trống")
    private String address;

    @Size(min = 8, max = 72)
    @Pattern(regexp = "(?sU).*\\S.*", message = "Mật khẩu không được để trống")
    @ToString.Exclude
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    @Size(max = 72)
    @ToString.Exclude
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String currentPassword;

    public void setEmail(String email) {
        this.email = email == null ? null : email.strip();
    }
}
