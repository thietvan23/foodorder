package com.haui.FoodApp.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.haui.FoodApp.auth_users.controller.AuthController;
import com.haui.FoodApp.auth_users.controller.UserController;
import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.auth_users.repository.UserRepository;
import com.haui.FoodApp.auth_users.dto.UserDTO;
import com.haui.FoodApp.auth_users.service.AuthServiceImpl;
import com.haui.FoodApp.service.CloudinaryService;
import com.haui.FoodApp.auth_users.service.UserServiceImpl;
import com.haui.FoodApp.carts.Service.CartServiceImpl;
import com.haui.FoodApp.carts.controller.CartController;
import com.haui.FoodApp.carts.entity.Cart;
import com.haui.FoodApp.carts.repository.CartItemRepository;
import com.haui.FoodApp.carts.repository.CartRepository;
import com.haui.FoodApp.config.ModelMapperConfig;
import com.haui.FoodApp.config.SecurityConfig;
import com.haui.FoodApp.email_notification.service.NotificationService;
import com.haui.FoodApp.exception.CustomAccessDeniedHandler;
import com.haui.FoodApp.exception.JwtAuthenticationEntryPoint;
import com.haui.FoodApp.menu.Repository.MenuRepository;
import com.haui.FoodApp.order.controller.OrderController;
import com.haui.FoodApp.order.entity.Order;
import com.haui.FoodApp.enums.PaymentGateway;
import com.haui.FoodApp.enums.PaymentStatus;
import com.haui.FoodApp.payment.entity.Payment;
import com.haui.FoodApp.order.repository.OrderItemRepository;
import com.haui.FoodApp.order.repository.OrderRepository;
import com.haui.FoodApp.order.service.OrderServiceImpl;
import com.haui.FoodApp.payment.controller.MockPaymentController;
import com.haui.FoodApp.payment.repository.PaymentRepository;
import com.haui.FoodApp.payment.service.MockPaymentService;
import com.haui.FoodApp.role.entity.Role;
import com.haui.FoodApp.role.repository.RoleRepository;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import jakarta.servlet.http.Cookie;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {AuthController.class, UserController.class, CartController.class,
        OrderController.class, MockPaymentController.class, SecurityApiTest.MenuProbe.class})
@ActiveProfiles("mock-payment")
@Import({SecurityApiTest.MenuProbe.class, SecurityConfig.class, JwtService.class, JwtAuthenticationEntryPoint.class, CustomAccessDeniedHandler.class,
        CustomUserDetailsService.class, CurrentUserService.class, AuthServiceImpl.class, UserServiceImpl.class,
        CartServiceImpl.class,
        OrderServiceImpl.class, MockPaymentService.class, ModelMapperConfig.class})
class SecurityApiTest {
    private static final String EMAIL = "demo@example.org";
    private static final String PASSWORD = "DemoPass123!";
    private static final String ACCOUNT = "/api/users/account";
    private static final SecretKey KEY = Jwts.SIG.HS256.key().build();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("jwt.secret", () -> Base64.getEncoder().encodeToString(KEY.getEncoded()));
        registry.add("jwt.expiration", () -> 60000);
        registry.add("app.cors.allowed-origins", () -> "https://shop.example.org");
    }

    // Controller chỉ dành cho test phân quyền khi chưa triển khai thực đơn.
    @RestController
    static class MenuProbe {
        @GetMapping("/api/menu")
        public List<String> list() {
            return List.of();
        }

        @PostMapping("/api/menu")
        public void add() {
        }
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JwtService jwt;
    @Autowired ModelMapper modelMapper;
    @Autowired PasswordEncoder encoder;
    @MockitoBean CloudinaryService cloudinaryService;
    @MockitoBean UserRepository users;
    @MockitoBean RoleRepository roles;
    @MockitoBean OrderRepository orders;
    @MockitoBean OrderItemRepository orderItems;
    @MockitoBean CartRepository carts;
    @MockitoBean CartItemRepository cartItems;
    @MockitoBean MenuRepository menus;
    @MockitoBean PaymentRepository payments;
    @MockitoBean NotificationService notifications;

    private User user;
    private Role role;
    private static String hash;

    @BeforeEach
    void setUp() {
        if (hash == null) {
            hash = encoder.encode(PASSWORD);
        }
        role = Role.builder().id(7L).role("USER").build();
        user = User.builder()
                .id(42L)
                .email(EMAIL)
                .name("Demo")
                .phoneNumber("0912345678")
                .address("Ha Noi")
                .password(hash)
                .roles(List.of(role))
                .build();

        when(users.findById(42L)).thenReturn(Optional.of(user));
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(roles.findByRole("USER")).thenReturn(Optional.of(role));
        when(users.saveAndFlush(any(User.class))).thenAnswer(call -> {
            User saved = call.getArgument(0);
            saved.setId(43L);
            return saved;
        });
    }

    private String bearer() {
        return "Bearer " + jwt.generateToken(new AccountPrincipal(user));
    }

    private ResultActions register(String email, String password, String requestedRole) throws Exception {
        return mvc.perform(post("/api/auth/register").contentType(APPLICATION_JSON)
                .content(json.writeValueAsBytes(Map.of("name", "Demo", "email", email, "password", password,
                        "phoneNumber", "0912345678", "address", "Ha Noi",
                        "roles", List.of(requestedRole), "role", requestedRole, "isActive", false))));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                .content(json.writeValueAsBytes(Map.of("email", email, "password", password))));
    }

    @Test
    void googleExchangeReturnsJwtAndExpiresHttpOnlyExchangeCookie() throws Exception {
        String exchangeToken = jwt.generateToken(new AccountPrincipal(user));
        mvc.perform(post("/api/auth/google/exchange")
                        .cookie(new Cookie("khaddo_google_exchange", exchangeToken))
                        .contentType(APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").value(exchangeToken))
                .andExpect(jsonPath("$.data.user.email").value(EMAIL))
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Max-Age=0")))
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("HttpOnly")));
    }

    @Test
    void tc01_registerNormalizesAndHashes() throws Exception {
        register(" Demo@Example.ORG ", PASSWORD, "USER").andExpect(status().isCreated())
                .andExpect(jsonPath("$.statusCode").value(201)).andExpect(jsonPath("$.data.id").value(43))
                .andExpect(jsonPath("$.data.isActive").value(true))
                .andExpect(jsonPath("$.data.active").doesNotExist())
                .andExpect(jsonPath("$.data.address").value("Ha Noi"))
                .andExpect(jsonPath("$.data.phoneNumber").value("0912345678"))
                .andExpect(jsonPath("$.data.email").value(EMAIL)).andExpect(jsonPath("$..password").doesNotExist());
        var saved = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(saved.capture());
        assertThat(saved.getValue().isActive()).isTrue();
        assertThat(encoder.matches(PASSWORD, saved.getValue().getPassword())).isTrue();
    }

    @Test
    void tc02_duplicateEmail() throws Exception {
        when(users.existsByEmail(EMAIL)).thenReturn(true);
        register(" DEMO@example.org ", PASSWORD, "USER").andExpect(status().isConflict())
                .andExpect(jsonPath("$.statusCode").value(409));
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void tc03_invalidEmail() throws Exception {
        register("not-an-email", PASSWORD, "USER").andExpect(status().isBadRequest());
    }

    @Test
    void tc04_invalidPassword() throws Exception {
        register(EMAIL, "short", "USER").andExpect(status().isBadRequest());
        register(EMAIL, "ấ".repeat(25), "USER").andExpect(status().isBadRequest());
    }

    @Test
    void tc05_noSelfAssignedAdmin() throws Exception {
        register(EMAIL, PASSWORD, "ADMIN").andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.roles", hasSize(1))).andExpect(jsonPath("$.data.roles[0]").value("USER"));
        verify(roles, never()).findByRole("ADMIN");
    }

    @Test
    void tc06_loginIssuesUsableJwt() throws Exception {
        var result = login(" Demo@Example.org ", PASSWORD).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(60))
                .andExpect(jsonPath("$.data.user.email").value(EMAIL))
                .andExpect(jsonPath("$.data.user.roles[0]").value("USER"))
                .andExpect(jsonPath("$.data.user.isActive").value(true))
                .andExpect(jsonPath("$.data.user.active").doesNotExist())
                .andExpect(jsonPath("$.data.email").doesNotExist())
                .andExpect(jsonPath("$..password").doesNotExist()).andReturn();
        var token = json.readTree(result.getResponse().getContentAsByteArray()).at("/data/token").asText();
        assertThat(jwt.verify(token)).containsOnlyKeys("sub", "uid", "iat", "exp");
        mvc.perform(get(ACCOUNT).header("Authorization", "Bearer " + token)).andExpect(status().isOk());
    }

    @Test
    void tc07_invalidCredentialsGiveSameResponse() throws Exception {
        var failure = login(EMAIL, "incorrect").andExpect(status().isUnauthorized()).andReturn();
        login("absent@example.org", PASSWORD).andExpect(status().isUnauthorized())
                .andExpect(content().bytes(failure.getResponse().getContentAsByteArray()));
    }

    @Test
    void tc08_disabledLogin() throws Exception {
        user.setActive(false);
        login(EMAIL, PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void tc09_missingJwt() throws Exception {
        mvc.perform(get(ACCOUNT)).andExpect(status().isUnauthorized()).andExpect(unauthenticated())
                .andExpect(jsonPath("$.statusCode").value(401));
    }

    @Test
    void tc10_validJwt() throws Exception {
        mvc.perform(get(ACCOUNT).header("Authorization", bearer())).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(EMAIL)).andExpect(header().doesNotExist("Set-Cookie"));
        verify(users).findByEmail(EMAIL);
    }

    @Test
    void tc11_expiredJwt() throws Exception {
        String expired = Jwts.builder().subject(EMAIL).claim("uid", user.getId())
                .expiration(Date.from(Instant.now().minusSeconds(60))).signWith(KEY).compact();
        mvc.perform(get(ACCOUNT).header("Authorization", "Bearer " + expired)).andExpect(status().isUnauthorized());
        verify(users, never()).findByEmail(any());
    }

    @Test
    void tc12_changedSignature() throws Exception {
        String token = bearer();
        int start = token.lastIndexOf('.') + 1;
        String changed = token.substring(0, start) + (token.charAt(start) == 'A' ? 'B' : 'A') + token.substring(start + 1);
        mvc.perform(get(ACCOUNT).header("Authorization", changed)).andExpect(status().isUnauthorized());
    }

    @Test
    void tc13_userCannotAdministerOrders() throws Exception {
        mvc.perform(get("/api/orders/all").header("Authorization", bearer())).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.statusCode").value(403));
        mvc.perform(put("/api/orders/update").header("Authorization", bearer())).andExpect(status().isForbidden());
        verifyNoInteractions(orders);
    }

    @Test
    void tc14_adminCanCountCustomers() throws Exception {
        role.setRole("ADMIN");
        mvc.perform(get("/api/orders/unique-customers").header("Authorization", bearer())).andExpect(status().isOk());
        verify(orders).countDistinctUsers();
    }

    @Test
    void tc15_accountIgnoresClientId() throws Exception {
        mvc.perform(get(ACCOUNT).param("userId", "99").header("Authorization", bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(42))
                .andExpect(jsonPath("$.data.roles[0]").value("USER")).andExpect(jsonPath("$..password").doesNotExist());
    }

    @Test
    void tc16_foreignCartItemCannotBeDeleted() throws Exception {
        when(carts.findByUserIdForUpdate(42L)).thenReturn(Optional.of(Cart.builder().cartItems(List.of()).build()));
        mvc.perform(delete("/api/cart/items/87").param("userId", "99").header("Authorization", bearer()))
                .andExpect(status().isNotFound());
        verify(carts).findByUserIdForUpdate(42L);
        verifyNoInteractions(cartItems);
    }

    @Test
    void tc17_foreignOrderAndItemNotVisible() throws Exception {
        mvc.perform(get("/api/orders/87").header("Authorization", bearer())).andExpect(status().isNotFound());
        mvc.perform(get("/api/orders/order-item/88").header("Authorization", bearer())).andExpect(status().isNotFound());
        verify(orders).findByIdAndUser_Id(87L, 42L);
        verify(orderItems).findByIdAndOrder_User_Id(88L, 42L);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"menuId\":7.5}",
            "{\"menuId\":7,\"quantity\":-0.5}",
            "{\"menuId\":7,\"quantity\":-1}",
            "{\"menuId\":7,\"quantity\":2147483648}",
            "{\"quantity\":1}"
    })
    void invalidCartInputDoesNotWrite(String body) throws Exception {
        mvc.perform(post("/api/cart/items").header("Authorization", bearer())
                        .contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode").value(400));
        verifyNoInteractions(carts, cartItems);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"id\":7.5,\"orderStatus\":\"CONFIRMED\"}",
            "{\"id\":7,\"orderStatus\":1}",
            "{\"id\":0,\"orderStatus\":\"CONFIRMED\"}",
            "{\"id\":7}"
    })
    void invalidStatusRequestDoesNotLockOrder(String body) throws Exception {
        role.setRole("ADMIN");
        mvc.perform(put("/api/orders/update").header("Authorization", bearer())
                        .contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode").value(400));
        verifyNoInteractions(orders);
    }

    @Test
    void tc18_guestCanReadMenu() throws Exception {
        mvc.perform(get("/api/menu")).andExpect(status().isOk()).andExpect(unauthenticated());
    }

    @Test
    void tc19_guestCannotWriteMenu() throws Exception {
        mvc.perform(post("/api/menu")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/menu").header("Authorization", bearer())).andExpect(status().isForbidden());
    }

    @Test
    void tc20_disableRevokesAccess() throws Exception {
        var token = bearer();
        user.setActive(false);
        mvc.perform(get(ACCOUNT).header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    @Test
    void adminWithoutUserCannotCheckOut() throws Exception {
        role.setRole("ADMIN");
        mvc.perform(post("/api/orders/checkout").header("Authorization", bearer())).andExpect(status().isForbidden());
    }

    @Test
    void paymentReadsRequireOwnershipOrAdmin() throws Exception {
        mvc.perform(get("/api/payment/87")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/payment/all").header("Authorization", bearer())).andExpect(status().isForbidden());
        mvc.perform(get("/api/payment/87").header("Authorization", bearer()).param("userId", "99"))
                .andExpect(status().isNotFound());
        verify(payments).findByIdAndUser_Id(87L, 42L);
        role.setRole("ADMIN");
        mvc.perform(get("/api/payment/all").header("Authorization", bearer())).andExpect(status().isOk());
        mvc.perform(get("/api/payment/87").header("Authorization", bearer())).andExpect(status().isNotFound());
        verify(payments).findById(87L);
    }

    @Test
    void repeatingSameMockPaymentReturnsOriginalTransaction() throws Exception {
        Order order = Order.builder().id(87L).user(user).paymentStatus(PaymentStatus.COMPLETED).build();
        Payment payment = Payment.builder().order(order).user(user).paymentGateway(PaymentGateway.MOCK)
                .paymentStatus(PaymentStatus.COMPLETED).transactionId("MOCK-original").build();
        when(orders.findByIdForPayment(87L, 42L)).thenReturn(Optional.of(order));
        when(payments.findByOrder_Id(87L)).thenReturn(Optional.of(payment));

        mvc.perform(post("/api/payment/mock").header("Authorization", bearer()).contentType(APPLICATION_JSON)
                        .content("""
                                {"orderId":87,"success":true}
                                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.transactionId").value("MOCK-original"));
        mvc.perform(post("/api/payment/mock").header("Authorization", bearer()).contentType(APPLICATION_JSON)
                        .content("""
                                {"orderId":87,"success":false}
                                """))
                .andExpect(status().isConflict());
        verify(payments, never()).save(any());
    }

    @Test
    void paymentRequiresOwnOrder() throws Exception {
        mvc.perform(post("/api/payment/mock").header("Authorization", bearer()).contentType(APPLICATION_JSON)
                .content("{\"orderId\":87,\"success\":true,\"userId\":99}")).andExpect(status().isNotFound());
        verify(orders).findByIdForPayment(87L, 42L);
        verifyNoInteractions(payments);
    }

    @Test
    void roleChangesApplyImmediately() throws Exception {
        role.setRole("ADMIN");
        var token = bearer();
        role.setRole("USER");
        mvc.perform(get("/api/orders/all").header("Authorization", token)).andExpect(status().isForbidden());
    }

    @Test
    void undeclaredRoutesDenied() throws Exception {
        mvc.perform(get("/api/unknown").header("Authorization", bearer())).andExpect(status().isForbidden());
    }

    @Test
    void corsAllowList() throws Exception {
        mvc.perform(options(ACCOUNT).header("Origin", "https://shop.example.org")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "https://shop.example.org"));
        mvc.perform(options(ACCOUNT).header("Origin", "https://other.example.org")
                        .header("Access-Control-Request-Method", "GET")).andExpect(status().isForbidden());
    }

    @Test
    void malformedAuthorizationRejected() throws Exception {
        for (String header : List.of("Bearer ", "Bearer malformed", "Basic abc")) {
            mvc.perform(get(ACCOUNT).header("Authorization", header)).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.statusCode").value(401));
        }
    }

    @Test
    void tokenDoesNotTransferToNewAccountWithSameEmail() throws Exception {
        String token = bearer();
        user.setId(48L);
        mvc.perform(get(ACCOUNT).header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    @Test
    void failureToLoadUserDoesNotExposeInternalError() throws Exception {
        when(users.findByEmail(EMAIL)).thenThrow(new IllegalStateException("internal detail"));
        mvc.perform(get(ACCOUNT).header("Authorization", bearer())).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.statusCode").value(500)).andExpect(jsonPath("$.message").value("Lỗi hệ thống"))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void registrationRequiresUserRole() throws Exception {
        when(roles.findByRole("USER")).thenReturn(Optional.empty());
        register(EMAIL, PASSWORD, "USER").andExpect(status().isNotFound());
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void cartAlwaysUsesAuthenticatedAccount() throws Exception {
        when(carts.findByUser_Id(42L)).thenReturn(Optional.of(Cart.builder().id(67L).cartItems(List.of()).build()));
        mvc.perform(get("/api/cart").param("userId", "99").header("Authorization", bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(67));
        verify(carts, never()).findByUser_Id(99L);
    }

    @Test
    void registrationRequiresPhoneAndAddress() throws Exception {
        for (String missing : List.of("address", "phoneNumber")) {
            Map<String, String> request = new java.util.HashMap<>();
            request.put("name", "Demo");
            request.put("email", EMAIL);
            request.put("password", PASSWORD);
            request.put("phoneNumber", "0912345678");
            request.put("address", "Ha Noi");
            request.put(missing, " ");

            mvc.perform(post("/api/auth/register").contentType(APPLICATION_JSON)
                            .content(json.writeValueAsBytes(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.statusCode").value(400));
        }
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void userMappingNeverCopiesPasswordAndUsesRoleNames() {
        user.setRoles(List.of(role, Role.builder().role("ADMIN").build()));
        UserDTO profile = modelMapper.map(user, UserDTO.class);

        assertThat(profile.getPassword()).isNull();
        assertThat(profile.getRoles()).containsExactly("USER", "ADMIN");
    }

    @Test
    void currentProfileUsesLatestAccountDetails() throws Exception {
        String token = bearer();
        user.setName("Tên mới");
        user.setAddress("Hai Phong");

        mvc.perform(get(ACCOUNT).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Tên mới"))
                .andExpect(jsonPath("$.data.address").value("Hai Phong"))
                .andExpect(jsonPath("$.data.phoneNumber").value("0912345678"))
                .andExpect(jsonPath("$.data.isActive").value(true))
                .andExpect(jsonPath("$.data.password").doesNotExist());
        verify(users).findById(42L);
    }
}
