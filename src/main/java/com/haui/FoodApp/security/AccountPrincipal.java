package com.haui.FoodApp.security;

import com.haui.FoodApp.auth_users.entity.User;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

public final class AccountPrincipal extends org.springframework.security.core.userdetails.User {
    private final Long id;

    public AccountPrincipal(User user) {
        super(user.getEmail(), user.getPassword(), user.isActive(), true, true, true,
                user.getRoles().stream().map(role -> new SimpleGrantedAuthority(role.getRole())).toList());
        id = user.getId();
    }

    public Long id() {
        return id;
    }
}
