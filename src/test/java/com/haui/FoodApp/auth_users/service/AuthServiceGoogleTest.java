package com.haui.FoodApp.auth_users.service;

import com.haui.FoodApp.auth_users.dto.LoginResponse;
import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.auth_users.repository.UserRepository;
import com.haui.FoodApp.role.entity.Role;
import com.haui.FoodApp.role.repository.RoleRepository;
import com.haui.FoodApp.security.AccountPrincipal;
import com.haui.FoodApp.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.modelmapper.ModelMapper;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceGoogleTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    private JwtService jwtService;
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        String secret = Base64.getEncoder().encodeToString(new byte[32]);
        jwtService = new JwtService(secret, 86_400_000);
        authService = new AuthServiceImpl(userRepository, roleRepository, passwordEncoder, jwtService,
                new ModelMapper(), authenticationManager);
    }

    @Test
    void googleLoginUsesExistingAccountWithoutChangingPasswordOrRoles() {
        User existing = user(42L, "existing@example.com", true);
        when(userRepository.findByEmail("existing@example.com")).thenReturn(Optional.of(existing));

        var response = authService.loginWithGoogle(" Existing@Example.com ", "Google Name");

        assertThat(response.getData()).isNotNull();
        assertThat(response.getData().getUser().getId()).isEqualTo(42L);
        assertThat(jwtService.verify(response.getData().getToken()).getSubject()).isEqualTo(existing.getEmail());
        assertThat(existing.getPassword()).isEqualTo("existing-password-hash");
        verify(userRepository, never()).saveAndFlush(any());
        verify(roleRepository, never()).findByRole(anyString());
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void googleLoginCreatesUserWithOnlyUserRoleAndRandomEncodedPassword() {
        Role userRole = Role.builder().id(1L).role("USER").build();
        when(userRepository.findByEmail("new@example.com")).thenReturn(Optional.empty());
        when(roleRepository.findByRole("USER")).thenReturn(Optional.of(userRole));
        when(passwordEncoder.encode(anyString())).thenReturn("bcrypt-hash");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(43L);
            return saved;
        });

        var response = authService.loginWithGoogle("new@example.com", "New Google User");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());
        User savedUser = userCaptor.getValue();
        assertThat(savedUser.getName()).isEqualTo("New Google User");
        assertThat(savedUser.getRoles()).containsExactly(userRole);
        assertThat(savedUser.getPassword()).isEqualTo("bcrypt-hash");
        verify(passwordEncoder).encode(anyString());
        assertThat(response.getData().getUser().getId()).isEqualTo(43L);
    }

    @Test
    void googleLoginRejectsInactiveExistingAccount() {
        when(userRepository.findByEmail("blocked@example.com"))
                .thenReturn(Optional.of(user(44L, "blocked@example.com", false)));

        assertThatThrownBy(() -> authService.loginWithGoogle("blocked@example.com", "Blocked User"))
                .isInstanceOf(BadCredentialsException.class);
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void exchangeRejectsExpiredOrInvalidJwt() {
        assertThatThrownBy(() -> authService.exchangeGoogleLogin("not-a-jwt"))
                .isInstanceOf(BadCredentialsException.class);
    }

    private User user(Long id, String email, boolean active) {
        Role userRole = Role.builder().id(1L).role("USER").build();
        return User.builder()
                .id(id)
                .name("Existing User")
                .email(email)
                .password("existing-password-hash")
                .isActive(active)
                .roles(new ArrayList<>(List.of(userRole)))
                .build();
    }
}
