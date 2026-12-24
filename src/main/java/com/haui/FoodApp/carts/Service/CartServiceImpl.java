package com.haui.FoodApp.carts.Service;

import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.auth_users.repository.UserRepository;
import com.haui.FoodApp.carts.dto.AddCartItemRequest;
import com.haui.FoodApp.carts.dto.CartDTO;
import com.haui.FoodApp.carts.entity.Cart;
import com.haui.FoodApp.carts.entity.CartItem;
import com.haui.FoodApp.carts.repository.CartItemRepository;
import com.haui.FoodApp.carts.repository.CartRepository;
import com.haui.FoodApp.exception.BadRequestException;
import com.haui.FoodApp.exception.NotFoundException;
import com.haui.FoodApp.menu.Repository.MenuRepository;
import com.haui.FoodApp.menu.entity.Menu;
import com.haui.FoodApp.response.Response;
import com.haui.FoodApp.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class CartServiceImpl implements CartService {
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ModelMapper modelMapper;
    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;
    private final MenuRepository menuRepository;

    @Override
    @Transactional(readOnly = true)
    public Response<CartDTO> getCart() {
        Long userId = currentUserService.getCurrentUserId();
        Cart cart = cartRepository.findByUser_Id(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy giỏ hàng"));

        // MenuDTO không chứa đánh giá. Chỉ tính tổng trên các dòng của giỏ hiện tại.
        CartDTO cartDTO = modelMapper.map(cart, CartDTO.class);
        BigDecimal totalPrice = BigDecimal.ZERO;
        long totalItems = 0;

        for (CartItem item : cart.getCartItems()) {
            totalPrice = totalPrice.add(item.getSubTotal());
            totalItems += item.getQuantity();
        }

        cartDTO.setQuantity(totalItems);
        cartDTO.setTotalAmount(totalPrice);

        return Response.<CartDTO>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Lấy giỏ hàng thành công")
                .data(cartDTO)
                .build();
    }

    @Override
    public Response<Void> addItemToCart(AddCartItemRequest request) {
        Long userId = currentUserService.getCurrentUserId();
        Long menuId = request.getMenuId();
        Integer requestedQuantity = request.getQuantity();

        if (menuId == null || menuId <= 0 || (requestedQuantity != null && requestedQuantity < 0)) {
            throw new BadRequestException("Mã món ăn hoặc số lượng không hợp lệ");
        }
        int quantity = requestedQuantity == null || requestedQuantity == 0 ? 1 : requestedQuantity;

        // Khi chưa có giỏ, khóa người dùng trước để hai request không cùng tạo giỏ.
        User user = userRepository.findForUpdateById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Cần đăng nhập lại"));
        Menu menu = menuRepository.findById(menuId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy món ăn"));
        Cart cart = cartRepository.findByUserIdForUpdate(userId)
                .orElseGet(() -> {
                    Cart newCart = Cart.builder().user(user).cartItems(new ArrayList<>()).build();
                    return cartRepository.save(newCart);
                });

        Optional<CartItem> optionalCartItem = findItemByMenu(cart, menuId);
        if (optionalCartItem.isPresent()) {
            CartItem cartItem = optionalCartItem.get();
            updateQuantity(cartItem, quantity);
        } else {
            CartItem newCartItem = CartItem.builder().menu(menu).cart(cart).build();
            cart.getCartItems().add(newCartItem);
            updateQuantity(newCartItem, quantity);
        }
        log.info("Đã thêm món vào giỏ, cartId={}, menuId={}", cart.getId(), menuId);

        return Response.<Void>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Thêm món vào giỏ hàng thành công")
                .build();
    }

    @Override
    public Response<Void> incrementItemQuantity(Long menuId) {
        Cart cart = currentCartForUpdate();
        CartItem item = findItemByMenu(cart, menuId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy món trong giỏ hàng"));

        updateQuantity(item, 1);

        return Response.<Void>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Tăng số lượng món trong giỏ hàng thành công")
                .build();
    }

    @Override
    public Response<Void> decrementItemQuantity(Long menuId) {
        Cart cart = currentCartForUpdate();
        CartItem item = findItemByMenu(cart, menuId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy món trong giỏ hàng"));

        // orphanRemoval xóa dòng khỏi database mà không ghi số lượng bằng 0.
        if (item.getQuantity() == 1) {
            cart.getCartItems().remove(item);
        } else {
            updateQuantity(item, -1);
        }

        return Response.<Void>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Giảm số lượng món trong giỏ hàng thành công")
                .build();
    }

    @Override
    public Response<Void> removeItem(Long cartItemId) {
        Cart cart = currentCartForUpdate();

        // Chỉ tìm trong collection của giỏ đã khóa để không xóa nhầm dòng của người khác.
        CartItem cartItem = cart.getCartItems().stream()
                .filter(item -> item.getId().equals(cartItemId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Không tìm thấy món trong giỏ hàng"));
        cart.getCartItems().remove(cartItem);

        return Response.<Void>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Xóa món khỏi giỏ hàng thành công")
                .build();
    }

    @Override
    public Response<Void> clearCart() {
        Cart cart = currentCartForUpdate();
        cart.getCartItems().clear();

        return Response.<Void>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Xóa tất cả món khỏi giỏ hàng thành công")
                .build();
    }

    private Cart currentCartForUpdate() {
        Long userId = currentUserService.getCurrentUserId();
        return cartRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy giỏ hàng"));
    }

    private Optional<CartItem> findItemByMenu(Cart cart, Long menuId) {
        return cart.getCartItems().stream()
                .filter(item -> item.getMenu().getId().equals(menuId))
                .findFirst();
    }

    private void updateQuantity(CartItem item, int change) {
        int quantity;
        try {
            quantity = Math.addExact(item.getQuantity(), change);
        } catch (ArithmeticException exception) {
            throw new BadRequestException("Số lượng món vượt giới hạn cho phép");
        }

        // Mọi thay đổi số lượng đều áp dụng giá hiện tại cho toàn bộ dòng.
        BigDecimal pricePerUnit = item.getMenu().getPrice();
        BigDecimal subtotal = pricePerUnit.multiply(BigDecimal.valueOf(quantity));

        item.setQuantity(quantity);
        item.setPricePerUnit(pricePerUnit);
        item.setSubTotal(subtotal);
        cartItemRepository.save(item);
    }
}
