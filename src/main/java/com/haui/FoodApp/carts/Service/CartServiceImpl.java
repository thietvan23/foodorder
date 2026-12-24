package com.haui.FoodApp.carts.Service;
import com.haui.FoodApp.security.CurrentUserService;
import com.haui.FoodApp.exception.BadRequestException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import com.haui.FoodApp.carts.dto.AddCartItemRequest;
import com.haui.FoodApp.auth_users.entity.User;
import com.haui.FoodApp.auth_users.repository.UserRepository;
import com.haui.FoodApp.carts.dto.CartDTO;
import com.haui.FoodApp.carts.entity.Cart;
import com.haui.FoodApp.carts.entity.CartItem;
import com.haui.FoodApp.exception.NotFoundException;
import com.haui.FoodApp.menu.Repository.MenuRepository;
import com.haui.FoodApp.menu.entity.Menu;
import com.haui.FoodApp.response.Response;
import org.modelmapper.ModelMapper;
import com.haui.FoodApp.carts.repository.CartItemRepository;
import com.haui.FoodApp.carts.repository.CartRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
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
    public Response<CartDTO> getCart(){
        log.info("Đã vào hàm lấy giỏ hàng");
        Long userId = currentUserService.getCurrentUserId();
        Cart cart = cartRepository.findByUser_Id(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy giỏ hàng cho người dùng với ID: " + userId));
        CartDTO cartDTO = modelMapper.map(cart, CartDTO.class);

        //tính tông giá trị của giỏ hàng
        BigDecimal totalPrice = BigDecimal.ZERO;
        if(cart.getCartItems() != null){
            for(CartItem cartItem : cart.getCartItems()){
                totalPrice = totalPrice.add(cartItem.getSubTotal());
            }
        }
        cartDTO.setTotalAmount(totalPrice);

        long totalItems = 0;
        if(cart.getCartItems() != null){
            for(CartItem item : cart.getCartItems()){
                totalItems += item.getQuantity();
            }
        }
        cartDTO.setQuantity(totalItems);

        return Response.<CartDTO>builder().statusCode(HttpStatus.OK.value()).message("Lay gio hang thanh cong").data(cartDTO).build();
    }

    @Override
    @Transactional
    public Response<?> addItemToCart(AddCartItemRequest cartDTO) {
        log.info("Đã vào hàm thêm món vào giỏ");
        Long menuId = cartDTO.getMenuId();
        Integer requestedQuantity = cartDTO.getQuantity();
        if(menuId == null || menuId <= 0 || (requestedQuantity != null && requestedQuantity < 0)){
            throw new BadRequestException("Mã món ăn hoặc số lượng không hợp lệ");
        }
        int quantity = requestedQuantity != null && requestedQuantity != 0 ? requestedQuantity : 1;

        Long userId = currentUserService.getCurrentUserId();
        User user = userRepository.findForUpdateById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Cần đăng nhập lại"));

        Menu menu = menuRepository.findById(menuId).orElseThrow(()->new NotFoundException("Khong tim thay menu"));
        log.info("Menu items found: {}", menu.getName());

        Cart cart = cartRepository.findByUserIdForUpdate(userId) // lay gio hang cua user, neu chua co thi tao moi
                .orElseGet(() -> {
                    Cart newCart = Cart.builder().user(user).cartItems(new ArrayList<>()).build();
                    return cartRepository.save(newCart);
                });
        //ktra mon da co trong gio hang chua, neu co thi cong don so luong, neu chua co thi tao moi
        Optional<CartItem> optionalCartItem = cart.getCartItems().stream().filter(item -> item.getMenu().getId().equals(menuId)).findFirst();
        if (optionalCartItem.isPresent()) {
            CartItem cartItem = optionalCartItem.get();
            cartItem.setQuantity(addQuantity(cartItem.getQuantity(), quantity));
            cartItem.setPricePerUnit(cartItem.getMenu().getPrice());
            cartItem.setSubTotal(cartItem.getMenu().getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity())));
            cartItemRepository.save(cartItem);
            log.info("Da cap nhat so luong mon trong gio hang: {} - So luong: {}", cartItem.getMenu().getName(), cartItem.getQuantity());
        } else {
            CartItem newCartItem = CartItem.builder().menu(menu).quantity(quantity).cart(cart).pricePerUnit(menu.getPrice()).subTotal(menu.getPrice().multiply(BigDecimal.valueOf(quantity))).build();
            cart.getCartItems().add(newCartItem);
            cartItemRepository.save(newCartItem);
            log.info("Da them mon moi vao gio hang: {} - So luong: {}", newCartItem.getMenu().getName(), newCartItem.getQuantity());
        }
        return Response.builder().statusCode(HttpStatus.OK.value()).message("Them mon vao gio hang thanh cong").build();
    }
    @Override
    public Response<?> incrementItemQuantity(Long menuId) {
        log.info("Đã vào hàm tăng số lượng món trong giỏ hàng");
        Long userId = currentUserService.getCurrentUserId();

        Cart cart = cartRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new NotFoundException("không tìm thấy giỏ hàng cho người dùng với ID: " + userId));
        CartItem cartItem = cart.getCartItems().stream().filter(item -> item.getMenu().getId().equals(menuId)).findFirst().orElseThrow(()-> new NotFoundException("không tìm thấy món trong giỏ hàng với menuId: " + menuId));
        cartItem.setQuantity(addQuantity(cartItem.getQuantity(), 1));
        cartItem.setPricePerUnit(cartItem.getMenu().getPrice());
        cartItem.setSubTotal(cartItem.getMenu().getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity())));
        cartItemRepository.save(cartItem);
        log.info("Đã tăng số lượng món trong giỏ hàng: {} - Số lượng: {}", cartItem.getMenu().getName(), cartItem.getQuantity());
        return Response.builder().statusCode(HttpStatus.OK.value()).message("Tăng số lượng món trong giỏ hàng thành công").build();
    }
    @Override
    public Response<?> decrementItemQuantity(Long menuId) {
        log.info("Đã vào hàm giảm số lượng món trong giỏ hàng");
        Long userId = currentUserService.getCurrentUserId();

        Cart cart = cartRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new NotFoundException("không tìm thấy giỏ hàng cho người dùng với ID: " + userId));
        CartItem cartItem = cart.getCartItems().stream().filter(item -> item.getMenu().getId().equals(menuId)).findFirst().orElseThrow(()-> new NotFoundException("không tìm thấy món trong giỏ hàng với menuId: " + menuId));
        if(cartItem.getQuantity() > 1){
            cartItem.setQuantity(cartItem.getQuantity() - 1);
            cartItem.setPricePerUnit(cartItem.getMenu().getPrice());
            cartItem.setSubTotal(cartItem.getMenu().getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity())));
            cartItemRepository.save(cartItem);
            log.info("Đã giam số lượng món trong giỏ hàng: {} - Số lượng: {}", cartItem.getMenu().getName(), cartItem.getQuantity());
        }else{
            cart.getCartItems().remove(cartItem);
            log.info("Đã xóa món khỏi giỏ hàng: {}", cartItem.getMenu().getName());
        }
        return Response.builder().statusCode(HttpStatus.OK.value()).message("Giảm số lượng món trong giỏ hàng thành công").build();
    }
    @Override
    public Response<?> removeItem(Long cartItemId) {
        log.info("Đã vào hàm xóa món khỏi cửa hàng");
        Long userId = currentUserService.getCurrentUserId();

        Cart cart = cartRepository.findByUserIdForUpdate(userId).orElseThrow(() -> new NotFoundException("không tìm thấy giỏ hàng cho người dùng với ID: " + userId));
        CartItem cartItem = cart.getCartItems().stream().filter(item -> cartItemId.equals(item.getId())).findFirst().orElseThrow(()-> new NotFoundException("không tìm thấy món trong giỏ hàng với cartItemId: " + cartItemId));
        cart.getCartItems().remove(cartItem);
        log.info("Đã xóa món khỏi giỏ hàng: {}", cartItem.getMenu().getName());
        return Response.builder().statusCode(HttpStatus.OK.value()).message("Xóa món khỏi giỏ hàng thành công").build();

    }
    @Override
    public Response<?> clearCart(){
        log.info("Đã vào hàm xóa tất cả món khỏi giỏ hàng");
        Long userId = currentUserService.getCurrentUserId();
        Cart cart = cartRepository.findByUserIdForUpdate(userId).orElseThrow(() -> new NotFoundException("không tìm thấy giỏ hàng cho người dùng với ID: " + userId));
        cart.getCartItems().clear();
        cartRepository.flush();
        log.info("Đã xóa tất cả món khỏi giỏ hàng của người dùng với ID: {}", userId);
        return Response.builder().statusCode(HttpStatus.OK.value()).message("Xóa tất cả món khỏi giỏ hàng thành công").build();
    }

    private int addQuantity(int current, int amount){
        try {
            return Math.addExact(current, amount);
        } catch (ArithmeticException exception) {
            throw new BadRequestException("Số lượng món vượt giới hạn cho phép");
        }
    }
}
