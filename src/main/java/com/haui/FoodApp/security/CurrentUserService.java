package com.haui.FoodApp.security;

import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.auth_users.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CurrentUserService {

    private final UserRepository userRepository;

    public Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof AccountPrincipal account)
                || !account.isEnabled()) {
            throw new AuthenticationCredentialsNotFoundException("Cần đăng nhập");
        }

        return account.id();
    }

    @Transactional(readOnly = true)
    public User getCurrentUser() {
        Long userId = getCurrentUserId();

        return userRepository.findById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Cần đăng nhập lại"));
    }
}
