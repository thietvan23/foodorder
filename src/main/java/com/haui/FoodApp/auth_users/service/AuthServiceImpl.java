package com.haui.FoodApp.auth_users.service;

import com.haui.FoodApp.auth_users.dto.LoginRequest;
import com.haui.FoodApp.auth_users.dto.LoginResponse;
import com.haui.FoodApp.auth_users.dto.RegisterRequest;
import com.haui.FoodApp.auth_users.dto.UserDTO;
import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.auth_users.repository.UserRepository;
import com.haui.FoodApp.exception.BadRequestException;
import com.haui.FoodApp.exception.ConflictException;
import com.haui.FoodApp.exception.NotFoundException;
import com.haui.FoodApp.response.Response;
import com.haui.FoodApp.role.entity.Role;
import com.haui.FoodApp.role.repository.RoleRepository;
import com.haui.FoodApp.security.AccountPrincipal;
import com.haui.FoodApp.security.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.modelmapper.ModelMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final ModelMapper modelMapper;
    private final AuthenticationManager authenticationManager;

    @Override
    @Transactional
    public Response<UserDTO> register(RegisterRequest registerRequest) {
        log.info("Bắt đầu xử lý đăng ký tài khoản");

        String email = registerRequest.getEmail().strip().toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email đã tồn tại");
        }

        checkPasswordLength(registerRequest.getPassword());

        // Chỉ lấy quyền mặc định từ database, bỏ qua quyền và trạng thái do client gửi.
        Role role = roleRepository.findByRole("USER")
                .orElseThrow(() -> new NotFoundException("Không tìm thấy vai trò USER"));

        String encodedPassword = passwordEncoder.encode(registerRequest.getPassword());

        // Hibernate lấy thời gian tạo và cập nhật từ PostgreSQL khi lưu.
        User user = User.builder()
                .name(registerRequest.getName().strip())
                .email(email)
                .password(encodedPassword)
                .phoneNumber(registerRequest.getPhoneNumber().strip())
                .address(registerRequest.getAddress().strip())
                .isActive(true)
                .roles(new ArrayList<>(List.of(role)))
                .build();

        User savedUser;
        try {
            savedUser = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            // Hai request có thể cùng vượt qua bước kiểm tra email trước khi ghi.
            if (exception.getCause() instanceof ConstraintViolationException constraint
                    && "23505".equals(constraint.getSQLState())
                    && "users_email_key".equals(constraint.getConstraintName())) {
                throw new ConflictException("Email đã tồn tại");
            }
            throw exception;
        }

        UserDTO userDTO = modelMapper.map(savedUser, UserDTO.class);

        log.info("Đăng ký thành công, userId={}", savedUser.getId());

        return Response.<UserDTO>builder()
                .statusCode(HttpStatus.CREATED.value())
                .message("Đăng ký tài khoản thành công")
                .data(userDTO)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Response<LoginResponse> login(LoginRequest loginRequest) {
        log.info("Bắt đầu xử lý đăng nhập");

        String email = loginRequest.getEmail().strip().toLowerCase(Locale.ROOT);
        checkPasswordLength(loginRequest.getPassword());

        // AuthenticationManager kiểm tra BCrypt và trạng thái tài khoản.
        UsernamePasswordAuthenticationToken credentials =
                UsernamePasswordAuthenticationToken.unauthenticated(email, loginRequest.getPassword());

        Authentication authentication = authenticationManager.authenticate(credentials);
        AccountPrincipal account = (AccountPrincipal) authentication.getPrincipal();

        User user = userRepository.findById(account.id())
                .filter(User::isActive)
                .orElseThrow(() -> new BadCredentialsException("Thông tin đăng nhập không hợp lệ"));

        String token = jwtService.generateToken(account);
        UserDTO userDTO = modelMapper.map(user, UserDTO.class);

        LoginResponse loginResponse = LoginResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .expiresIn(jwtService.getExpirationSeconds())
                .user(userDTO)
                .build();

        log.info("Đăng nhập thành công, userId={}", user.getId());

        return Response.<LoginResponse>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Đăng nhập thành công")
                .data(loginResponse)
                .build();
    }

    @Override
    @Transactional
    public Response<LoginResponse> loginWithGoogle(String email, String googleName) {
        if (email == null || email.isBlank()) {
            throw new BadCredentialsException("Không thể xác thực tài khoản Google");
        }

        String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail).orElseGet(() -> createGoogleUser(normalizedEmail, googleName));
        if (!user.isActive()) {
            throw new BadCredentialsException("Tài khoản không thể đăng nhập");
        }

        AccountPrincipal account = new AccountPrincipal(user);
        String token = jwtService.generateToken(account);
        UserDTO userDTO = modelMapper.map(user, UserDTO.class);
        LoginResponse loginResponse = LoginResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .expiresIn(jwtService.getExpirationSeconds())
                .user(userDTO)
                .build();

        log.info("Đăng nhập Google thành công, userId={}", user.getId());
        return Response.<LoginResponse>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Đăng nhập Google thành công")
                .data(loginResponse)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Response<LoginResponse> exchangeGoogleLogin(String token) {
        Claims claims;
        try {
            claims = jwtService.verify(token);
        } catch (JwtException | IllegalArgumentException exception) {
            throw new BadCredentialsException("Phiên đăng nhập Google đã hết hạn hoặc không hợp lệ");
        }

        User user = userRepository.findByEmail(claims.getSubject())
                .filter(User::isActive)
                .orElseThrow(() -> new BadCredentialsException("Tài khoản không thể đăng nhập"));
        AccountPrincipal account = new AccountPrincipal(user);
        if (!jwtService.isValidFor(claims, account)) {
            throw new BadCredentialsException("Phiên đăng nhập Google không hợp lệ");
        }

        LoginResponse loginResponse = LoginResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .expiresIn(jwtService.getExpirationSeconds())
                .user(modelMapper.map(user, UserDTO.class))
                .build();
        return Response.<LoginResponse>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Đăng nhập Google thành công")
                .data(loginResponse)
                .build();
    }

    private User createGoogleUser(String email, String googleName) {
        Role userRole = roleRepository.findByRole("USER")
                .orElseThrow(() -> new NotFoundException("Không tìm thấy vai trò USER"));
        byte[] randomPassword = new byte[32];
        SECURE_RANDOM.nextBytes(randomPassword);
        String name = googleName == null || googleName.isBlank()
                ? email.substring(0, email.indexOf('@'))
                : googleName.strip();
        if (name.length() > 255) {
            name = name.substring(0, 255);
        }

        User newUser = User.builder()
                .name(name)
                .email(email)
                .password(passwordEncoder.encode(Base64.getUrlEncoder().withoutPadding().encodeToString(randomPassword)))
                .isActive(true)
                .roles(new ArrayList<>(List.of(userRole)))
                .build();

        User savedUser = userRepository.saveAndFlush(newUser);
        log.info("Tạo tài khoản từ Google, userId={}", savedUser.getId());
        return savedUser;
    }

    private void checkPasswordLength(String password) {
        // BCrypt giới hạn theo số byte, còn @Size đếm ký tự.
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadRequestException("Mật khẩu vượt quá 72 byte");
        }
    }
}
