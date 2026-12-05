package com.haui.FoodApp.auth_users.dto;

import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
//import com.kolu.FoodApp.role.entity.RoleDTO;

import lombok.Data;

@Data
// don't include null objects while making Json
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class UserDTO {
    private Long id;

    private String email;
    private String name;
    private String phoneNumber;
    private String profileUrl;

    // only take password as a request and don't send it with response.
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    private boolean isActive;

    private String address;
    //private List<RoleDTO> roles;

    private MultipartFile imageFile;
}