package com.haui.FoodApp.auth_users.repository;

import com.haui.FoodApp.auth_users.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
}
