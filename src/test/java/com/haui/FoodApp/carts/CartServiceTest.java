package com.haui.FoodApp.carts;

import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.auth_users.repository.UserRepository;
import com.haui.FoodApp.carts.Service.CartServiceImpl;
import com.haui.FoodApp.carts.dto.AddCartItemRequest;
import com.haui.FoodApp.carts.dto.CartDTO;
import com.haui.FoodApp.carts.entity.Cart;
import com.haui.FoodApp.carts.entity.CartItem;
import com.haui.FoodApp.carts.repository.CartItemRepository;
import com.haui.FoodApp.carts.repository.CartRepository;
import com.haui.FoodApp.config.ModelMapperConfig;
import com.haui.FoodApp.exception.BadRequestException;
import com.haui.FoodApp.exception.NotFoundException;
import com.haui.FoodApp.menu.Repository.MenuRepository;
import com.haui.FoodApp.menu.entity.Menu;
import com.haui.FoodApp.security.CurrentUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringJUnitConfig(ModelMapperConfig.class)
class CartServiceTest {

    @Autowired
    private ModelMapper modelMapper;

    private final CartRepository carts = mock(CartRepository.class);
    private final CartItemRepository items = mock(CartItemRepository.class);
    private final CurrentUserService current = mock(CurrentUserService.class);
    private final UserRepository users = mock(UserRepository.class);
    private final MenuRepository menus = mock(MenuRepository.class);

    private final User customer = User.builder().id(42L).build();
    private final Cart cart = Cart.builder().id(9L).user(customer).cartItems(new ArrayList<>()).build();
    private final Menu menu = Menu.builder().id(7L).price(new BigDecimal("12.345")).build();
    private CartServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CartServiceImpl(carts, items, modelMapper, current, users, menus);
        when(current.getCurrentUserId()).thenReturn(42L);
        when(users.findForUpdateById(42L)).thenReturn(Optional.of(customer));
        when(carts.findByUser_Id(42L)).thenReturn(Optional.of(cart));
        when(carts.findByUserIdForUpdate(42L)).thenReturn(Optional.of(cart));
        when(menus.findById(7L)).thenReturn(Optional.of(menu));
    }

    private AddCartItemRequest request(Integer quantity) {
        AddCartItemRequest request = new AddCartItemRequest();
        request.setMenuId(7L);
        request.setQuantity(quantity);
        return request;
    }

    @Test
    void cartMapsSubtotalAndSumsUsingDecimalValues() {
        service.addItemToCart(request(2));
        CartDTO result = service.getCart().getData();

        assertThat(result.getQuantity()).isEqualTo(2);
        assertThat(result.getTotalAmount()).isEqualByComparingTo("24.690");
        assertThat(result.getCartItems().getFirst().getSubtotal()).isEqualByComparingTo("24.690");
    }

    @Test
    void absentCartDoesNotCreateOneOnRead() {
        when(carts.findByUser_Id(42L)).thenReturn(Optional.empty());
        assertThatThrownBy(service::getCart).isInstanceOf(NotFoundException.class);
        verify(carts, never()).save(any());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = 0)
    void firstItemDefaultsToOneAndCreatesCart(Integer quantity) {
        when(carts.findByUserIdForUpdate(42L)).thenReturn(Optional.empty());
        when(carts.save(any(Cart.class))).thenAnswer(call -> call.getArgument(0));
        service.addItemToCart(request(quantity));

        verify(users).findForUpdateById(42L);
        verify(carts).save(any(Cart.class));
        verify(items).save(org.mockito.ArgumentMatchers.argThat(item ->
                item.getCart().getUser() == customer && item.getQuantity() == 1));
    }

    @Test
    void repeatedAddsAndQuantityChangesUseLatestPrice() {
        service.addItemToCart(request(2));
        menu.setPrice(new BigDecimal("15.25"));
        service.addItemToCart(request(3));

        assertThat(cart.getCartItems()).hasSize(1);
        CartItem item = cart.getCartItems().getFirst();
        assertThat(item.getQuantity()).isEqualTo(5);
        assertThat(item.getPricePerUnit()).isEqualByComparingTo("15.25");
        assertThat(item.getSubTotal()).isEqualByComparingTo("76.25");

        menu.setPrice(BigDecimal.TEN);
        service.incrementItemQuantity(7L);
        assertThat(item.getPricePerUnit()).isEqualByComparingTo("10");
        assertThat(item.getSubTotal()).isEqualByComparingTo("60");

        menu.setPrice(new BigDecimal("11.50"));
        service.decrementItemQuantity(7L);
        assertThat(item.getPricePerUnit()).isEqualByComparingTo("11.50");
        assertThat(item.getSubTotal()).isEqualByComparingTo("57.50");
    }

    @Test
    void rejectNegativeOrOverflowingQuantity() {
        assertThatThrownBy(() -> service.addItemToCart(request(-1))).isInstanceOf(BadRequestException.class);
        service.addItemToCart(request(Integer.MAX_VALUE));
        assertThatThrownBy(() -> service.addItemToCart(request(1))).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.incrementItemQuantity(7L)).isInstanceOf(BadRequestException.class);
        assertThat(cart.getCartItems().getFirst().getQuantity()).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void missingMenuOrLineReturnsNotFound() {
        when(menus.findById(7L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.addItemToCart(request(1))).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.incrementItemQuantity(7L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.decrementItemQuantity(7L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void removingLastUnitAndClearingUseOrphanRemoval() {
        service.addItemToCart(request(1));
        service.decrementItemQuantity(7L);
        assertThat(cart.getCartItems()).isEmpty();

        service.addItemToCart(request(2));
        cart.getCartItems().getFirst().setId(56L);
        assertThatThrownBy(() -> service.removeItem(55L)).isInstanceOf(NotFoundException.class);
        service.removeItem(56L);
        assertThat(cart.getCartItems()).isEmpty();

        service.addItemToCart(request(1));
        service.clearCart();
        service.clearCart();
        assertThat(cart.getCartItems()).isEmpty();
        verify(items, never()).delete(any());
        verify(carts, never()).delete(any());
    }
}
