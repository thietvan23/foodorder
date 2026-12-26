package com.haui.FoodApp.review;

import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.auth_users.repository.UserRepository;
import com.haui.FoodApp.config.ModelMapperConfig;
import com.haui.FoodApp.config.SecurityConfig;
import com.haui.FoodApp.enums.OrderStatus;
import com.haui.FoodApp.exception.CustomAccessDeniedHandler;
import com.haui.FoodApp.exception.JwtAuthenticationEntryPoint;
import com.haui.FoodApp.menu.Repository.MenuRepository;
import com.haui.FoodApp.menu.entity.Menu;
import com.haui.FoodApp.order.entity.Order;
import com.haui.FoodApp.order.repository.OrderItemRepository;
import com.haui.FoodApp.order.repository.OrderRepository;
import com.haui.FoodApp.review.controller.ReviewController;
import com.haui.FoodApp.review.entity.Review;
import com.haui.FoodApp.review.repository.ReviewRepository;
import com.haui.FoodApp.review.service.ReviewServiceImpl;
import com.haui.FoodApp.role.entity.Role;
import com.haui.FoodApp.security.AccountPrincipal;
import com.haui.FoodApp.security.CurrentUserService;
import com.haui.FoodApp.security.CustomUserDetailsService;
import com.haui.FoodApp.security.JwtService;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ReviewController.class)
@Import({SecurityConfig.class, JwtService.class, JwtAuthenticationEntryPoint.class, CustomAccessDeniedHandler.class,
        CustomUserDetailsService.class, CurrentUserService.class, ReviewServiceImpl.class, ModelMapperConfig.class})
class ReviewApiTest {

    private static final String REVIEWS = "/api/reviews";
    private static final String VALID = "{\"orderId\":51,\"menuId\":7,\"rating\":9,\"comment\":\"Rất ngon\"}";

    @Autowired private MockMvc mvc;
    @Autowired private JwtService jwt;
    @MockitoBean private UserRepository users;
    @MockitoBean private ReviewRepository reviews;
    @MockitoBean private MenuRepository menus;
    @MockitoBean private OrderRepository orders;
    @MockitoBean private OrderItemRepository orderItems;

    private User user;
    private Menu menu;
    private Order order;
    private String bearer;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        String secret = Base64.getEncoder().encodeToString(Jwts.SIG.HS256.key().build().getEncoded());
        registry.add("jwt.secret", () -> secret);
        registry.add("jwt.expiration", () -> 60000);
    }

    @BeforeEach
    void setUp() {
        user = User.builder().id(42L).name("Linh").email("linh@example.org").password("hash")
                .roles(List.of(new Role(1L, "USER"))).build();
        menu = Menu.builder().id(7L).name("Phở bò").build();
        order = Order.builder().id(51L).user(user).orderStatus(OrderStatus.DELIVERED).build();
        bearer = "Bearer " + jwt.generateToken(new AccountPrincipal(user));

        when(users.findByEmail("linh@example.org")).thenReturn(Optional.of(user));
        when(users.findById(42L)).thenReturn(Optional.of(user));
        when(menus.findById(7L)).thenReturn(Optional.of(menu));
        when(menus.existsById(7L)).thenReturn(true);
        when(orders.findByIdAndUser_Id(51L, 42L)).thenReturn(Optional.of(order));
        when(orderItems.existsByOrderIdAndMenuId(51L, 7L)).thenReturn(true);
        when(reviews.save(any(Review.class))).thenAnswer(call -> {
            Review saved = call.getArgument(0);
            saved.setId(90L);
            return saved;
        });
    }

    private ResultActions send(String body) throws Exception {
        return mvc.perform(post(REVIEWS).header("Authorization", bearer)
                .contentType(APPLICATION_JSON).content(body));
    }

    @Test
    void createsReviewForDeliveredItemAndIgnoresClientIdentity() throws Exception {
        send("{\"id\":1,\"userId\":99,\"username\":\"Khác\",\"orderId\":51,\"menuId\":7,\"rating\":9,\"comment\":\"Rất ngon\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statusCode").value(201))
                .andExpect(jsonPath("$.data.id").value(90))
                .andExpect(jsonPath("$.data.orderId").value(51))
                .andExpect(jsonPath("$.data.menuId").value(7))
                .andExpect(jsonPath("$.data.menuName").value("Phở bò"))
                .andExpect(jsonPath("$.data.username").value("Linh"))
                .andExpect(jsonPath("$.data.rating").value(9));

        ArgumentCaptor<Review> saved = ArgumentCaptor.forClass(Review.class);
        verify(reviews).save(saved.capture());
        assertThat(saved.getValue().getUser()).isSameAs(user);
        assertThat(saved.getValue().getOrder()).isSameAs(order);
        assertThat(saved.getValue().getComment()).isEqualTo("Rất ngon");
    }

    @Test
    void adminCanReviewOwnDeliveredOrder() throws Exception {
        user.setRoles(List.of(new Role(2L, "ADMIN")));
        send(VALID).andExpect(status().isCreated());
    }

    @Test
    void guestCannotCreateReview() throws Exception {
        mvc.perform(post(REVIEWS).contentType(APPLICATION_JSON).content(VALID))
                .andExpect(status().isUnauthorized());
        verify(reviews, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"orderId\":51,\"menuId\":7}",
            "{\"orderId\":51,\"menuId\":7,\"rating\":0}",
            "{\"orderId\":51,\"menuId\":7,\"rating\":11}",
            "{\"orderId\":51,\"menuId\":7,\"rating\":8.5}",
            "{\"orderId\":51,\"rating\":8}",
            "{\"menuId\":7,\"rating\":8}"
    })
    void rejectsInvalidInput(String body) throws Exception {
        send(body).andExpect(status().isBadRequest());
        verify(reviews, never()).save(any());
    }

    @Test
    void rejectsCommentOver500Characters() throws Exception {
        send("{\"orderId\":51,\"menuId\":7,\"rating\":8,\"comment\":\"" + "a".repeat(501) + "\"}")
                .andExpect(status().isBadRequest());
        verify(reviews, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = "DELIVERED", mode = EnumSource.Mode.EXCLUDE)
    void rejectsOrderNotDelivered(OrderStatus orderStatus) throws Exception {
        order.setOrderStatus(orderStatus);
        send(VALID).andExpect(status().isBadRequest());
        verify(reviews, never()).save(any());
    }

    @Test
    void foreignOrderIsNotVisible() throws Exception {
        when(orders.findByIdAndUser_Id(51L, 42L)).thenReturn(Optional.empty());
        send(VALID).andExpect(status().isNotFound());
        verify(orders, never()).findById(any());
        verify(reviews, never()).save(any());
    }

    @Test
    void rejectsItemOutsideOrderAndDuplicateReview() throws Exception {
        when(orderItems.existsByOrderIdAndMenuId(51L, 7L)).thenReturn(false);
        send(VALID).andExpect(status().isBadRequest());

        when(orderItems.existsByOrderIdAndMenuId(51L, 7L)).thenReturn(true);
        when(reviews.existsByUserIdAndMenuIdAndOrderId(42L, 7L, 51L)).thenReturn(true);
        send(VALID).andExpect(status().isConflict());
        verify(reviews, never()).save(any());
    }

    @Test
    void guestReadsReviewsWithoutPrivateDetails() throws Exception {
        Review review = Review.builder().id(90L).user(user).menu(menu).order(order).rating(9).build();
        when(reviews.findByMenuIdOrderByIdDesc(7L)).thenReturn(List.of(review));

        mvc.perform(get(REVIEWS + "/menu-item/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].username").value("Linh"))
                .andExpect(jsonPath("$.data[0].rating").value(9))
                .andExpect(jsonPath("$..email").doesNotExist())
                .andExpect(jsonPath("$..password").doesNotExist());
    }

    @Test
    void guestReadsAverageAndZeroWhenNoReview() throws Exception {
        when(reviews.calculateAverageRatingByMenuId(7L)).thenReturn(8.5).thenReturn(null);
        mvc.perform(get(REVIEWS + "/menu-item/rating/7")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(8.5));
        mvc.perform(get(REVIEWS + "/menu-item/rating/7")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(0.0));
    }

    @Test
    void unknownMenuReturnsNotFound() throws Exception {
        mvc.perform(get(REVIEWS + "/menu-item/99")).andExpect(status().isNotFound());
        mvc.perform(get(REVIEWS + "/menu-item/rating/99")).andExpect(status().isNotFound());
    }
}
