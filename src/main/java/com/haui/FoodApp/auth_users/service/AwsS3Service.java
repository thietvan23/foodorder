package com.haui.FoodApp.auth_users.service;

import org.springframework.web.multipart.MultipartFile;

public interface AwsS3Service {

    String uploadProfileImage(MultipartFile imageFile);

    void deleteProfileImage(String profileUrl);
}
