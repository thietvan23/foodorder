package com.haui.FoodApp.auth_users.service;

import com.haui.FoodApp.auth_users.dto.UpdateUserRequest;
import com.haui.FoodApp.auth_users.dto.UserDTO;
import com.haui.FoodApp.response.Response;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface UserService {

    Response<UserDTO> getCurrentUser();

    Response<UserDTO> updateUser(UpdateUserRequest updateUserRequest, MultipartFile imageFile);

    Response<Void> deactivateUser();

    Response<List<UserDTO>> getAllUsers();
}
