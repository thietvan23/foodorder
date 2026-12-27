package com.haui.FoodApp.auth_users.service;

import com.haui.FoodApp.auth_users.dto.LoginRequest;
import com.haui.FoodApp.auth_users.dto.LoginResponse;
import com.haui.FoodApp.auth_users.dto.RegisterRequest;
import com.haui.FoodApp.auth_users.dto.UserDTO;
import com.haui.FoodApp.response.Response;

public interface AuthService {

    Response<UserDTO> register(RegisterRequest registerRequest);

    Response<LoginResponse> login(LoginRequest loginRequest);

    Response<LoginResponse> loginWithGoogle(String email, String name);

    Response<LoginResponse> exchangeGoogleLogin(String token);
}
