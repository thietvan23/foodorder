package com.haui.FoodApp.security;

import com.haui.FoodApp.auth_users.controller.AuthController;
import com.haui.FoodApp.auth_users.controller.UserController;
import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.auth_users.repository.UserRepository;
import com.haui.FoodApp.auth_users.service.AuthServiceImpl;
import com.haui.FoodApp.auth_users.service.AwsS3ServiceImpl;
import com.haui.FoodApp.auth_users.service.UserServiceImpl;
import com.haui.FoodApp.config.AwsS3Config;
import com.haui.FoodApp.config.ModelMapperConfig;
import com.haui.FoodApp.config.SecurityConfig;
import com.haui.FoodApp.email_notification.service.NotificationService;
import com.haui.FoodApp.exception.CustomAccessDeniedHandler;
import com.haui.FoodApp.exception.JwtAuthenticationEntryPoint;
import com.haui.FoodApp.role.controller.RoleController;
import com.haui.FoodApp.role.entity.Role;
import com.haui.FoodApp.role.repository.RoleRepository;
import com.haui.FoodApp.role.service.RoleServiceImpl;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Utilities;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {UserController.class, AuthController.class, RoleController.class})
@Import({SecurityConfig.class, JwtService.class, JwtAuthenticationEntryPoint.class, CustomAccessDeniedHandler.class,
        CustomUserDetailsService.class, CurrentUserService.class, AuthServiceImpl.class, UserServiceImpl.class,
        RoleServiceImpl.class, ModelMapperConfig.class, AwsS3ServiceImpl.class, AwsS3Config.class})
class AccountRoleApiTest {

    private static final String UPDATE = "/api/users/update";
    private static final String DEACTIVATE = "/api/users/deactivate";
    private static final String ROLES = "/api/roles";
    private static final String EMAIL = "demo@example.org";
    private static final String PASSWORD = "DemoPass123!";
    private static final String OLD_KEY = "profile/02c49c8c-7451-40e6-99b4-eaffa428f3ef.png";
    private static final String OLD_URL = "https://foodapp-tests.s3.eu-west-1.amazonaws.com/" + OLD_KEY;

    @Autowired private MockMvc mvc;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JwtService jwt;
    @Autowired private AwsS3Config config;
    @MockitoBean private UserRepository users;
    @MockitoBean private RoleRepository roles;
    @MockitoBean private S3Client s3;
    @MockitoBean private NotificationService notifications;

    private User user;
    private Role authority;
    private String bearer;
    private static String passwordHash;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        String secret = Base64.getEncoder().encodeToString(Jwts.SIG.HS256.key().build().getEncoded());
        registry.add("jwt.secret", () -> secret);
        registry.add("jwt.expiration", () -> 60000);
    }

    @BeforeEach
    void setUp() {
        if (passwordHash == null) {
            passwordHash = encoder.encode(PASSWORD);
        }
        authority = Role.builder().id(10L).role("USER").build();
        user = User.builder()
                .id(42L)
                .name("Demo")
                .email(EMAIL)
                .password(passwordHash)
                .profileUrl(OLD_URL)
                .roles(List.of(authority))
                .build();
        bearer = "Bearer " + jwt.generateToken(new AccountPrincipal(user));

        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(users.findForUpdateById(42L)).thenReturn(Optional.of(user));
        when(users.saveAndFlush(user)).thenReturn(user);
        when(roles.findForUpdateById(10L)).thenReturn(Optional.of(authority));
        when(roles.findForUpdateByRole("ADMIN")).thenReturn(Optional.of(authority));
        when(roles.saveAndFlush(any(Role.class))).thenAnswer(call -> call.getArgument(0));

        config.setBucket("foodapp-tests");
        config.setRegion("eu-west-1");
        when(s3.utilities()).thenReturn(S3Utilities.builder().region(Region.EU_WEST_1).build());
    }

    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private MockMultipartHttpServletRequestBuilder update() {
        MockMultipartHttpServletRequestBuilder request = multipart(HttpMethod.PUT, UPDATE);
        request.header("Authorization", bearer);
        return request;
    }

    private MockMultipartFile image(String format) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), format, bytes);
        return new MockMultipartFile("imageFile", "untrusted.txt", "text/plain", bytes.toByteArray());
    }

    private ResultActions createRole() throws Exception {
        return mvc.perform(post(ROLES).header("Authorization", bearer).contentType(APPLICATION_JSON)
                .content("{\"id\":42,\"role\":\" staff \"}"));
    }

    @Test
    void tc01_updateName() throws Exception {
        mvc.perform(update().param("name", " Linh "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Linh"))
                .andExpect(jsonPath("$.data.email").value(EMAIL))
                .andExpect(jsonPath("$..password").doesNotExist());
    }

    @Test
    void tc02_updateAddressAndPhone() throws Exception {
        mvc.perform(update().param("address", " Ha Noi ").param("phoneNumber", "0900000000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.address").value("Ha Noi"))
                .andExpect(jsonPath("$.data.phoneNumber").value("0900000000"));
    }

    @Test
    void tc03_changeEmailAndRejectPreviousToken() throws Exception {
        mvc.perform(update().param("email", " NEW@Example.org ").param("currentPassword", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("new@example.org"));
        mvc.perform(get("/api/users/account").header("Authorization", bearer))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tc04_duplicateEmail() throws Exception {
        when(users.existsByEmailIgnoreCaseAndIdNot("used@example.org", 42L)).thenReturn(true);
        mvc.perform(update().param("email", "used@example.org").param("currentPassword", PASSWORD))
                .andExpect(status().isConflict());
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void tc05_changePassword() throws Exception {
        mvc.perform(update().param("password", "Replacement123").param("currentPassword", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..password").doesNotExist())
                .andExpect(jsonPath("$..currentPassword").doesNotExist());
        assertThat(encoder.matches("Replacement123", user.getPassword())).isTrue();
    }

    @Test
    void tc06_incorrectCurrentPassword() throws Exception {
        mvc.perform(update().param("password", "Replacement123").param("currentPassword", "wrong"))
                .andExpect(status().isForbidden());
        assertThat(user.getPassword()).isEqualTo(passwordHash);
    }

    @Test
    void tc07_replacePhotoOnlyAfterCommit() throws Exception {
        TransactionSynchronizationManager.initSynchronization();
        mvc.perform(update().file(image("png")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profileUrl").isString());
        ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3).putObject(request.capture(), any(RequestBody.class));
        assertThat(request.getValue().key()).matches("profile/[0-9a-f-]{36}\\.png");
        assertThat(request.getValue().contentType()).isEqualTo("image/png");
        verify(s3, never()).deleteObject(any(DeleteObjectRequest.class));

        TransactionSynchronizationManager.getSynchronizations().getFirst()
                .afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
        ArgumentCaptor<DeleteObjectRequest> deletion = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3).deleteObject(deletion.capture());
        assertThat(deletion.getValue().key()).isEqualTo(OLD_KEY);
    }

    @Test
    void tc08_rejectFakeImage() throws Exception {
        MockMultipartFile file = new MockMultipartFile("imageFile", "avatar.png", "image/png", new byte[64]);
        mvc.perform(update().file(file)).andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void tc09_rejectOversizeImage() throws Exception {
        MockMultipartFile file = new MockMultipartFile("imageFile", new byte[5242881]);
        mvc.perform(update().file(file)).andExpect(status().isPayloadTooLarge());
    }

    @Test
    void tc10_profileRequiresAuthentication() throws Exception {
        mvc.perform(multipart(HttpMethod.PUT, UPDATE).param("name", "Demo"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tc11_deactivationPreservesRolesAndUser() throws Exception {
        mvc.perform(delete(DEACTIVATE).header("Authorization", bearer).param("userId", "99"))
                .andExpect(status().isOk());
        assertThat(user.isActive()).isFalse();
        assertThat(user.getRoles()).containsExactly(authority);
        verify(users).saveAndFlush(user);
        verify(users, never()).delete(any());
    }

    @Test
    void tc12_disabledAccountCannotLogIn() throws Exception {
        user.setActive(false);
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                        .content("{\"email\":\"demo@example.org\",\"password\":\"DemoPass123!\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tc13_disabledAccountCannotUseOldToken() throws Exception {
        user.setActive(false);
        mvc.perform(update().param("name", "Demo")).andExpect(status().isUnauthorized());
    }

    @Test
    void tc14_adminSeesAllAccountsWithoutCredentials() throws Exception {
        authority.setRole("ADMIN");
        User inactive = User.builder().name("An").isActive(false).password(passwordHash).build();
        when(users.findAll(Sort.by("name").descending())).thenReturn(List.of(user, inactive));
        mvc.perform(get("/api/users/all").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[1].isActive").value(false))
                .andExpect(jsonPath("$.data[0].roles[0]").value("ADMIN"))
                .andExpect(jsonPath("$..password").doesNotExist())
                .andExpect(jsonPath("$..orders").doesNotExist());
    }

    @Test
    void tc15_userCannotListAccounts() throws Exception {
        mvc.perform(get("/api/users/all").header("Authorization", bearer)).andExpect(status().isForbidden());
    }

    @Test
    void tc16_adminCanListRoles() throws Exception {
        authority.setRole("ADMIN");
        when(roles.findAll(Sort.by("id"))).thenReturn(List.of(authority));
        mvc.perform(get(ROLES).header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].role").value("ADMIN"));
    }

    @Test
    void tc17_createNormalizedRoleIgnoringClientId() throws Exception {
        authority.setRole("ADMIN");
        createRole().andExpect(status().isCreated())
                .andExpect(jsonPath("$.statusCode").value(201))
                .andExpect(jsonPath("$.data.id").doesNotExist())
                .andExpect(jsonPath("$.data.role").value("STAFF"));
    }

    @Test
    void tc18_duplicateRole() throws Exception {
        authority.setRole("ADMIN");
        when(roles.existsByRole("STAFF")).thenReturn(true);
        createRole().andExpect(status().isConflict());
    }

    @Test
    void tc19_updateRole() throws Exception {
        authority.setRole("ADMIN");
        Role staff = Role.builder().id(20L).role("STAFF").build();
        when(roles.findForUpdateById(20L)).thenReturn(Optional.of(staff));
        mvc.perform(put(ROLES).header("Authorization", bearer).contentType(APPLICATION_JSON)
                        .content("{\"id\":20,\"role\":\"manager\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("MANAGER"));
    }

    @Test
    void tc20_deleteUnusedRole() throws Exception {
        authority.setRole("ADMIN");
        Role staff = Role.builder().id(20L).role("STAFF").build();
        when(roles.findForUpdateById(20L)).thenReturn(Optional.of(staff));
        mvc.perform(delete(ROLES + "/20").header("Authorization", bearer)).andExpect(status().isOk());
        verify(roles).delete(staff);
    }

    @Test
    void tc21_roleInUse() throws Exception {
        authority.setRole("ADMIN");
        Role staff = Role.builder().id(20L).role("STAFF").build();
        when(roles.findForUpdateById(20L)).thenReturn(Optional.of(staff));
        when(users.existsByRoles_Id(20L)).thenReturn(true);
        mvc.perform(delete(ROLES + "/20").header("Authorization", bearer)).andExpect(status().isConflict());
        verify(roles, never()).delete(any());
    }

    @Test
    void tc22_protectedRolesCannotBeModifiedOrDeleted() throws Exception {
        authority.setRole("ADMIN");
        Role standard = Role.builder().id(11L).role("USER").build();
        when(roles.findForUpdateById(11L)).thenReturn(Optional.of(standard));
        for (long roleId : List.of(10L, 11L)) {
            mvc.perform(delete(ROLES + "/" + roleId).header("Authorization", bearer))
                    .andExpect(status().isConflict());
            mvc.perform(put(ROLES).header("Authorization", bearer).contentType(APPLICATION_JSON)
                            .content("{\"id\":" + roleId + ",\"role\":\"MANAGER\"}"))
                    .andExpect(status().isConflict());
        }
    }

    @Test
    void tc23_userCannotManageRoles() throws Exception {
        mvc.perform(get(ROLES).header("Authorization", bearer)).andExpect(status().isForbidden());
        createRole().andExpect(status().isForbidden());
        mvc.perform(put(ROLES).header("Authorization", bearer)).andExpect(status().isForbidden());
        mvc.perform(delete(ROLES + "/10").header("Authorization", bearer)).andExpect(status().isForbidden());
    }

    @Test
    void tc24_protectedFieldsCannotBeChanged() throws Exception {
        mvc.perform(update().param("name", "Demo").param("roles", "ADMIN").param("id", "99")
                        .param("profileUrl", "https://other.example/avatar").param("isActive", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles[0]").value("USER"))
                .andExpect(jsonPath("$.data.id").value(42))
                .andExpect(jsonPath("$.data.profileUrl").value(OLD_URL))
                .andExpect(jsonPath("$.data.isActive").value(true));
    }

    @Test
    void tc25_failedUploadPreservesOldPhoto() throws Exception {
        when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenThrow(S3Exception.builder().statusCode(503).build());
        mvc.perform(update().file(image("jpeg"))).andExpect(status().isServiceUnavailable());
        assertThat(user.getProfileUrl()).isEqualTo(OLD_URL);
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void tc26_lastAdminCannotDeactivate() throws Exception {
        authority.setRole("ADMIN");
        when(users.countByIsActiveTrueAndRoles_Role("ADMIN")).thenReturn(1L);
        mvc.perform(delete(DEACTIVATE).header("Authorization", bearer)).andExpect(status().isConflict());
        verify(roles).findForUpdateByRole("ADMIN");
        assertThat(user.isActive()).isTrue();
    }

    @Test
    void rollbackDeletesOnlyNewPhoto() throws Exception {
        TransactionSynchronizationManager.initSynchronization();
        when(users.saveAndFlush(user)).thenThrow(new DataIntegrityViolationException("rollback"));
        mvc.perform(update().file(image("jpeg"))).andExpect(status().isInternalServerError());
        TransactionSynchronizationManager.getSynchronizations().getFirst()
                .afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);

        ArgumentCaptor<DeleteObjectRequest> deletion = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3).deleteObject(deletion.capture());
        assertThat(deletion.getValue().key()).endsWith(".jpeg").isNotEqualTo(OLD_KEY);
    }

    @Test
    void noBucketAllowsTextUpdatesOnly() throws Exception {
        config.setBucket("");
        mvc.perform(update().param("address", "Hue")).andExpect(status().isOk());
        mvc.perform(update().file(image("png")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.statusCode").value(503));
    }

    @Test
    void rejectBlankFieldsMissingPasswordsAndOversizeUtf8() throws Exception {
        mvc.perform(update().param("name", "  ")).andExpect(status().isBadRequest());
        mvc.perform(update().param("email", "change@example.org")).andExpect(status().isBadRequest());
        mvc.perform(update().param("password", "ấ".repeat(25)).param("currentPassword", PASSWORD))
                .andExpect(status().isBadRequest());
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void roleUpdateRequiresIdAndUniqueName() throws Exception {
        authority.setRole("ADMIN");
        mvc.perform(put(ROLES).header("Authorization", bearer).contentType(APPLICATION_JSON)
                        .content("{\"role\":\"STAFF\"}"))
                .andExpect(status().isBadRequest());
        when(roles.existsByRole("ADMIN")).thenReturn(true);
        when(roles.findForUpdateById(20L)).thenReturn(Optional.of(Role.builder().id(20L).role("STAFF").build()));
        mvc.perform(put(ROLES).header("Authorization", bearer).contentType(APPLICATION_JSON)
                        .content("{\"id\":20,\"role\":\"admin\"}"))
                .andExpect(status().isConflict());
    }
}
