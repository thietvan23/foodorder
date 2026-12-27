package com.haui.FoodApp.order;

import com.haui.FoodApp.carts.Service.CartServiceImpl;
import com.haui.FoodApp.carts.repository.CartItemRepository;
import com.haui.FoodApp.menu.Repository.MenuRepository;
import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.auth_users.repository.UserRepository;
import com.haui.FoodApp.carts.entity.Cart;
import com.haui.FoodApp.carts.entity.CartItem;
import com.haui.FoodApp.carts.repository.CartRepository;
import com.haui.FoodApp.config.ModelMapperConfig;
import com.haui.FoodApp.email_notification.dto.NotificationDTO;
import com.haui.FoodApp.email_notification.service.NotificationService;
import com.haui.FoodApp.enums.OrderStatus;
import com.haui.FoodApp.enums.PaymentStatus;
import com.haui.FoodApp.exception.BadRequestException;
import com.haui.FoodApp.exception.ConflictException;
import com.haui.FoodApp.exception.NotFoundException;
import com.haui.FoodApp.menu.entity.Menu;
import com.haui.FoodApp.order.dto.OrderDTO;
import com.haui.FoodApp.order.dto.OrderItemDTO;
import com.haui.FoodApp.order.dto.UpdateOrderStatusRequest;
import com.haui.FoodApp.order.entity.Order;
import com.haui.FoodApp.order.entity.OrderItem;
import com.haui.FoodApp.order.repository.OrderItemRepository;
import com.haui.FoodApp.order.repository.OrderRepository;
import com.haui.FoodApp.order.service.OrderServiceImpl;
import com.haui.FoodApp.role.entity.Role;
import com.haui.FoodApp.security.CurrentUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SpringJUnitConfig(ModelMapperConfig.class)
class OrderServiceTest {

    @Autowired
    private ModelMapper modelMapper;

    private final OrderRepository orders = mock(OrderRepository.class);
    private final OrderItemRepository items = mock(OrderItemRepository.class);
    private final CartRepository carts = mock(CartRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final CurrentUserService current = mock(CurrentUserService.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final TemplateEngine templates = mock(TemplateEngine.class);
    private final User customer = User.builder().id(42L).address("Hà Nội")
            .roles(List.of(new Role(1L, "USER"))).build();
    private final Menu menu = Menu.builder().id(7L).price(BigDecimal.TEN).build();
    private final Cart cart = Cart.builder().id(3L).user(customer).cartItems(new ArrayList<>()).build();
    private final Order order = Order.builder().id(51L).user(customer).totalAmount(BigDecimal.TEN).build();
    private OrderServiceImpl service;

    @BeforeEach
    void setUp() {
        CartServiceImpl cartService = new CartServiceImpl(carts, mock(CartItemRepository.class),
                modelMapper, current, users, mock(MenuRepository.class));
        service = new OrderServiceImpl(orders, items, users, modelMapper, carts, cartService, current,
                notifications, templates);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "basePaymentLink", "http://localhost:5173");
        when(current.getCurrentUserId()).thenReturn(42L);
        when(current.getCurrentUser()).thenReturn(customer);
        when(users.findForUpdateById(42L)).thenReturn(Optional.of(customer));
        when(carts.findByUserIdForUpdate(42L)).thenReturn(Optional.of(cart));
    }

    private void addLine(Menu dish, int quantity, BigDecimal price) {
        cart.getCartItems().add(CartItem.builder()
                .cart(cart)
                .menu(dish)
                .quantity(quantity)
                .pricePerUnit(price)
                .subTotal(BigDecimal.ZERO)
                .build());
    }

    @Test
    void checkoutRecomputesBothLinesFromStoredUnitPricesAndReturnsPersistedOrder() {
        addLine(menu, 2, new BigDecimal("12.345"));
        addLine(Menu.builder().id(8L).build(), 3, new BigDecimal("0.10"));
        when(orders.save(any(Order.class))).thenAnswer(call -> {
            Order saved = call.getArgument(0);
            saved.setId(51L);
            saved.setOrderDate(LocalDateTime.now());
            assertThat(saved.getOrderItems()).isNullOrEmpty();
            return saved;
        });
        when(items.saveAll(any())).thenAnswer(call -> {
            List<OrderItem> lines = call.getArgument(0);
            assertThat(lines).hasSize(2);
            for (OrderItem item : lines) {
                assertThat(item.getOrder().getId()).isEqualTo(51L);
            }
            return lines;
        });

        OrderDTO result = service.placeOrderFromCart().getData();
        assertThat(result.getId()).isEqualTo(51L);
        assertThat(result.getOrderDate()).isNotNull();
        assertThat(result.getUser()).isNull();
        assertThat(result.getOrderStatus()).isEqualTo(OrderStatus.INITIALIZED);
        assertThat(result.getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(result.getTotalAmount()).isEqualByComparingTo("24.99");
        assertThat(result.getOrderItems()).extracting(OrderItemDTO::getMenuId).containsExactly(7L, 8L);
        assertThat(result.getOrderItems().getFirst().getSubtotal()).isEqualByComparingTo("24.690");
        assertThat(cart.getCartItems()).isEmpty();
        verify(carts).flush();
        verify(items).saveAll(any());
        verify(notifications).sendNotification(any(NotificationDTO.class));
        org.mockito.ArgumentCaptor<Context> emailContext =
                org.mockito.ArgumentCaptor.forClass(Context.class);
        verify(templates).process(org.mockito.ArgumentMatchers.eq("order-confirmation"), emailContext.capture());
        assertThat(emailContext.getValue().getVariable("paymentLink"))
                .isEqualTo("http://localhost:5173/orders/51");
    }

    @Test
    void failedItemWriteDoesNotClearCart() {
        addLine(menu, 1, BigDecimal.ONE);
        when(orders.save(any(Order.class))).thenAnswer(call -> call.getArgument(0));
        when(items.saveAll(any())).thenThrow(new IllegalStateException("Ghi chi tiết thất bại"));
        assertThatThrownBy(service::placeOrderFromCart).isInstanceOf(IllegalStateException.class);
        assertThat(cart.getCartItems()).hasSize(1);
        verify(carts, never()).flush();
        verifyNoInteractions(notifications);
    }

    @Test
    void failedOrderWriteDoesNotClearCart() {
        addLine(menu, 1, BigDecimal.ONE);
        when(orders.save(any(Order.class))).thenThrow(new IllegalStateException("Ghi đơn thất bại"));
        assertThatThrownBy(service::placeOrderFromCart).isInstanceOf(IllegalStateException.class);
        assertThat(cart.getCartItems()).hasSize(1);
        verify(carts, never()).flush();
    }

    @Test
    void rejectsMissingAddressMissingCartAndEmptyCart() {
        customer.setAddress("   ");
        assertThatThrownBy(service::placeOrderFromCart).isInstanceOf(NotFoundException.class);
        customer.setAddress("Hà Nội");
        assertThatThrownBy(service::placeOrderFromCart).isInstanceOf(BadRequestException.class);
        when(carts.findByUserIdForUpdate(42L)).thenReturn(Optional.empty());
        assertThatThrownBy(service::placeOrderFromCart).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(orders);
    }

    @ParameterizedTest
    @CsvSource({"0,10", "-1,10", "1,-1", "1,"})
    void invalidLinesPreventCheckout(int quantity, BigDecimal price) {
        addLine(menu, quantity, price);
        assertThatThrownBy(service::placeOrderFromCart).isInstanceOf(BadRequestException.class);
        verifyNoInteractions(orders);
    }

    @Test
    void historyIsScopedAndDoesNotExposeUserOrChangeMenu() {
        when(orders.findByUserOrderByOrderDateDesc(customer)).thenReturn(List.of()).thenReturn(List.of(order));
        OrderItem item = OrderItem.builder().id(31L).order(order).menu(menu).quantity(2)
                .pricePerUnit(BigDecimal.ONE).subtotal(BigDecimal.valueOf(2)).build();
        order.setOrderItems(List.of(item));
        when(items.findByIdAndOrder_User_Id(31L, 42L)).thenReturn(Optional.of(item));

        assertThat(service.getOrdersOfUser().getData()).isEmpty();
        OrderDTO result = service.getOrdersOfUser().getData().getFirst();
        assertThat(result.getUser()).isNull();
        assertThat(result.getOrderItems().getFirst().getMenu().getPrice()).isEqualByComparingTo("1");
        assertThat(service.getOrderItemById(31L).getData().getPricePerUnit()).isEqualByComparingTo("1");
        assertThat(menu.getPrice()).isEqualByComparingTo("10");
    }

    @Test
    void adminCanReadAnotherCustomersOrderAndLine() {
        User admin = User.builder().id(99L).roles(List.of(new Role(2L, "ADMIN"))).build();
        when(current.getCurrentUser()).thenReturn(admin);
        when(orders.findById(51L)).thenReturn(Optional.of(order));
        when(items.findById(31L)).thenReturn(Optional.of(OrderItem.builder().order(order).id(31L).build()));
        assertThat(service.getOrderById(51L).getData().getId()).isEqualTo(51L);
        assertThat(service.getOrderItemById(31L).getData().getId()).isEqualTo(31L);
    }

    @ParameterizedTest
    @CsvSource({"-1,10", "0,0", "1,101"})
    void invalidPaginationRejectedBeforeQuery(int page, int size) {
        assertThatThrownBy(() -> service.getAllOrders(null, page, size)).isInstanceOf(BadRequestException.class);
        verifyNoInteractions(orders);
    }

    @Test
    void delegatesFilteringPaginationAndDistinctCountToDatabase() {
        PageRequest page = PageRequest.of(2, 5, Sort.by(Sort.Direction.DESC, "id"));
        when(orders.findByOrderStatus(OrderStatus.INITIALIZED, page))
                .thenReturn(new PageImpl<>(List.of(order), page, 11));
        when(orders.countDistinctUsers()).thenReturn(3L);

        assertThat(service.getAllOrders(OrderStatus.INITIALIZED, 2, 5).getData().getTotalElements()).isEqualTo(11);
        assertThat(service.countUniqueCustomers().getData()).isEqualTo(3L);
    }

    @ParameterizedTest
    @EnumSource(OrderStatus.class)
    void checksEveryTargetFromLockedStatus(OrderStatus initial) {
        Map<OrderStatus, Set<OrderStatus>> transitions = Map.of(
                OrderStatus.INITIALIZED, Set.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED),
                OrderStatus.CONFIRMED, Set.of(OrderStatus.ON_THE_WAY, OrderStatus.CANCELLED),
                OrderStatus.ON_THE_WAY, Set.of(OrderStatus.DELIVERED));

        for (OrderStatus next : OrderStatus.values()) {
            Order locked = Order.builder().id(51L).orderStatus(initial).totalAmount(BigDecimal.TEN).build();
            when(orders.findByIdForUpdate(51L)).thenReturn(Optional.of(locked));
            when(orders.save(locked)).thenReturn(locked);
            UpdateOrderStatusRequest request = new UpdateOrderStatusRequest();
            request.setId(51L);
            request.setOrderStatus(next);

            if (next == initial || transitions.getOrDefault(initial, Set.of()).contains(next)) {
                OrderDTO result = service.updateOrderStatus(request).getData();
                assertThat(result.getOrderStatus()).isEqualTo(next);
                assertThat(result.getTotalAmount()).isEqualByComparingTo("10");
                assertThat(result.getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
            } else {
                assertThatThrownBy(() -> service.updateOrderStatus(request)).isInstanceOf(ConflictException.class);
                assertThat(locked.getOrderStatus()).isEqualTo(initial);
            }
            if (locked.getOrderStatus() == initial) {
                verify(orders, never()).save(locked);
            } else {
                verify(orders).save(locked);
            }
        }
    }
}
