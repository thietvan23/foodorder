package com.haui.FoodApp.auth_users.service;

import com.haui.FoodApp.auth_users.dto.UpdateUserRequest;
import com.haui.FoodApp.auth_users.dto.UserDTO;
import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.auth_users.repository.UserRepository;
import com.haui.FoodApp.email_notification.dto.NotificationDTO;
import com.haui.FoodApp.email_notification.service.NotificationService;
import com.haui.FoodApp.enums.NotificationType;
import com.haui.FoodApp.exception.BadRequestException;
import com.haui.FoodApp.exception.ConflictException;
import com.haui.FoodApp.response.Response;
import com.haui.FoodApp.role.entity.Role;
import com.haui.FoodApp.role.repository.RoleRepository;
import com.haui.FoodApp.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserServiceImpl implements UserService {

    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final com.haui.FoodApp.service.CloudinaryService cloudinaryService;
    private final ModelMapper modelMapper;
    private final NotificationService notificationService;
    private final TemplateEngine templateEngine;

    @Override
    @Transactional(readOnly = true)
    public Response<UserDTO> getCurrentUser() {
        User user = currentUserService.getCurrentUser();

        UserDTO userDTO = modelMapper.map(user, UserDTO.class);

        log.info("Lấy thông tin tài khoản thành công, userId={}", user.getId());

        return Response.<UserDTO>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Thông tin tài khoản")
                .data(userDTO)
                .build();
    }

    @Override
    @Transactional
    public Response<UserDTO> updateUser(UpdateUserRequest updateUserRequest, MultipartFile imageFile) {
        User user = getCurrentUserForUpdate();

        String name = updateUserRequest.getName();
        String phoneNumber = updateUserRequest.getPhoneNumber();
        String address = updateUserRequest.getAddress();
        String email = updateUserRequest.getEmail();
        String password = updateUserRequest.getPassword();

        if (name == null && phoneNumber == null && address == null
                && email == null && password == null && imageFile == null) {
            throw new BadRequestException("Chưa cung cấp thông tin cần cập nhật");
        }

        if (email != null) {
            email = email.strip().toLowerCase(Locale.ROOT);
            if (email.isBlank() || email.length() > 255) {
                throw new BadRequestException("Email không hợp lệ");
            }
        }
        boolean emailChanged = email != null && !email.equals(user.getEmail());

        // Kiểm tra mật khẩu trước khi tra cứu email hoặc ghi thay đổi nhạy cảm.
        if (emailChanged || password != null) {
            String currentPassword = updateUserRequest.getCurrentPassword();
            if (currentPassword == null || currentPassword.isBlank()) {
                throw new BadRequestException("Cần nhập mật khẩu hiện tại");
            }
            if (currentPassword.getBytes(StandardCharsets.UTF_8).length > 72
                    || !passwordEncoder.matches(currentPassword, user.getPassword())) {
                throw new AccessDeniedException("Mật khẩu hiện tại không chính xác");
            }
        }

        if (emailChanged && userRepository.existsByEmailIgnoreCaseAndIdNot(email, user.getId())) {
            throw new ConflictException("Email đã tồn tại");
        }

        // Chỉ ghi các trường hồ sơ được phép, giữ nguyên dữ liệu không có trong request.
        if (name != null) {
            user.setName(name.strip());
        }
        if (phoneNumber != null) {
            user.setPhoneNumber(phoneNumber.strip());
        }
        if (address != null) {
            user.setAddress(address.strip());
        }
        if (emailChanged) {
            user.setEmail(email);
        }
        if (password != null) {
            if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw new BadRequestException("Mật khẩu vượt quá 72 byte");
            }
            user.setPassword(passwordEncoder.encode(password));
        }

        if (imageFile != null) {
            String previousUrl = user.getProfileUrl();
            String newUrl = cloudinaryService.upload(imageFile, "profile");

            // Chỉ xóa ảnh khi biết chắc kết quả của transaction PostgreSQL.
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_COMMITTED && previousUrl != null) {
                        cloudinaryService.delete(previousUrl);
                    } else if (status == STATUS_ROLLED_BACK) {
                        cloudinaryService.delete(newUrl);
                    }
                }
            });
            user.setProfileUrl(newUrl);
        }

        // @UpdateTimestamp lấy thời gian từ database khi Hibernate ghi thay đổi.
        User savedUser = userRepository.saveAndFlush(user);
        UserDTO userDTO = modelMapper.map(savedUser, UserDTO.class);
        log.info("Cập nhật tài khoản thành công, userId={}", user.getId());

        String message = emailChanged
                ? "Cập nhật tài khoản thành công. Vui lòng đăng nhập lại bằng email mới"
                : "Cập nhật tài khoản thành công";

        return Response.<UserDTO>builder()
                .statusCode(HttpStatus.OK.value())
                .message(message)
                .data(userDTO)
                .build();
    }

    @Override
    @Transactional
    public Response<Void> deactivateUser() {
        User user = getCurrentUserForUpdate();

        for (Role role : user.getRoles()) {
            if ("ADMIN".equals(role.getRole())) {
                // Các ADMIN cùng khóa một bản ghi trước khi đếm trong câu truy vấn kế tiếp.
                roleRepository.findForUpdateByRole("ADMIN")
                        .orElseThrow(() -> new ConflictException("Không tìm thấy vai trò ADMIN"));

                long activeAdmins = userRepository.countByIsActiveTrueAndRoles_Role("ADMIN");
                if (activeAdmins <= 1) {
                    throw new ConflictException("Không thể vô hiệu hóa ADMIN hoạt động cuối cùng");
                }
                break;
            }
        }

        user.setActive(false);
        userRepository.saveAndFlush(user);
        log.info("Vô hiệu hóa tài khoản, userId={}", user.getId());

        sendDeactivationEmail(user);

        return Response.<Void>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Vô hiệu hóa tài khoản thành công")
                .build();
    }

    @Override
    @PreAuthorize("hasAuthority('ADMIN')")
    @Transactional(readOnly = true)
    public Response<List<UserDTO>> getAllUsers() {
        List<User> users = userRepository.findAll(Sort.by("name").descending());

        List<UserDTO> userDTOs = new ArrayList<>();
        for (User user : users) {
            UserDTO userDTO = modelMapper.map(user, UserDTO.class);
            userDTOs.add(userDTO);
        }

        return Response.<List<UserDTO>>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Lấy danh sách người dùng thành công")
                .data(userDTOs)
                .build();
    }

    private void sendDeactivationEmail(User user) {
        Context context = new Context();
        context.setVariable("customerName", user.getName());
        context.setVariable("email", user.getEmail());
        context.setVariable("deactivationDate",
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
        context.setVariable("currentYear", Year.now().getValue());

        String htmlContent = templateEngine.process("account-deactivation-confirmation", context);

        notificationService.sendNotification(
                NotificationDTO.builder()
                        .recipient(user.getEmail())
                        .subject("Xác nhận vô hiệu hóa tài khoản")
                        .body(htmlContent)
                        .isHtml(true)
                        .type(NotificationType.EMAIL)
                        .build());
    }

    // Khóa trước khi đọc để hai lần đổi ảnh hoặc vô hiệu hóa không ghi đè nhau.
    private User getCurrentUserForUpdate() {
        Long userId = currentUserService.getCurrentUserId();

        return userRepository.findForUpdateById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Cần đăng nhập lại"));
    }
}
