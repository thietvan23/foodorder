package com.kolu.FoodApp.carts.Service;
import com.kolu.FoodApp.auth_users.entity.User;
import com.kolu.FoodApp.auth_users.repository.UserRepository;
import com.kolu.FoodApp.carts.dto.CartDTO;
import com.kolu.FoodApp.carts.dto.CartItemDTO;
import com.kolu.FoodApp.carts.entity.Cart;
import com.kolu.FoodApp.carts.entity.CartItem;
import com.kolu.FoodApp.exception.NotFoundException;
import com.kolu.FoodApp.menu.Repository.MenuRepository;
import com.kolu.FoodApp.menu.entity.Menu;
import com.kolu.FoodApp.response.Response;
import org.modelmapper.ModelMapper;
import com.kolu.FoodApp.carts.repository.CartItemRepository;
import com.kolu.FoodApp.carts.repository.CartRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.data.crossstore.ChangeSetPersister;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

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
    private final RestClient.Builder builder;
    private final UserRepository userRepository;
    private final MenuRepository menuRepository;

    @Override
    @Transactional(readOnly = true)
    public Response<CartDTO> getCart(Long userId){
        log.info("Đã vào hàm lấy giỏ hàng");
        Cart cart = cartRepository.findByUser_Id(userId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy giỏ hàng cho người dùng với ID: " + userId));
        CartDTO cartDTO = modelMapper.map(cart, CartDTO.class);

        //tính tông giá trị của giỏ hàng
        BigDecimal totalPrice = BigDecimal.ZERO;
        if(cart.getCartItems() != null){
            for(CartItem cartItem : cart.getCartItems()){
                totalPrice = totalPrice.add(cartItem.getSubTotal());
            }
        }
        cartDTO.setTotalAmount(totalPrice);

        //xóa review khỏi response
        if(cart.getCartItems() != null){
            for(CartItem cartItem : cart.getCartItems()){
                cartItem.getMenu().setReviews(null);
            }
        }
        int totalItems = 0;
        for(CartItem item : cart.getCartItems()){
            totalItems += item.getQuantity();
        }
        cartDTO.setQuantity(totalItems);

        return Response.<CartDTO>builder().statusCode(HttpStatus.OK.value()).message("Lay gio hang thanh cong").data(cartDTO).build();
    }

    @Override
    @Transactional
    public Response<?> addItemToCart(CartDTO cartDTO, Long userId) {
        log.info("Đã vào hàm thêm món vào giỏ");
        Long menuId = cartDTO.getMenuId();
        int quantity = cartDTO.getQuantity() != 0 ? cartDTO.getQuantity() : 1; // Nếu quantity không được cung cấp, mặc định là 1

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Test user not found"));

        Menu menu = menuRepository.findById(menuId).orElseThrow(()->new NotFoundException("Khong tim thay menu"));
        log.info("Menu items found: {}", menu.getName());

        Cart cart = cartRepository.findByUserIdForUpdate(userId) // lay gio hang cua user, neu chua co thi tao moi
                .orElseGet(() -> {
                    Cart newCart = Cart.builder().user(user).cartItems(new ArrayList<>()).build();
                    return cartRepository.save(newCart);
                });
        log.info("Cart items saved: {}", cart.getCartItems());
        //ktra mon da co trong gio hang chua, neu co thi cong don so luong, neu chua co thi tao moi
        Optional<CartItem> optionalCartItem = cart.getCartItems().stream().filter(item -> item.getMenu().getId().equals(menuId)).findFirst();
        if (optionalCartItem.isPresent()) {
            CartItem cartItem = optionalCartItem.get();
            cartItem.setQuantity(cartItem.getQuantity() + quantity);
            cartItem.setSubTotal(cartItem.getMenu().getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity())));
            cartItemRepository.save(cartItem);
            log.info("Da cap nhat so luong mon trong gio hang: {} - So luong: {}", cartItem.getMenu().getName(), cartItem.getQuantity());
        } else {
            CartItem newCartItem = CartItem.builder().menu(menu).quantity(quantity).cart(cart).pricePerUnit(menu.getPrice()).subTotal(menu.getPrice().multiply(BigDecimal.valueOf(quantity))).build();
            cart.getCartItems().add(newCartItem);
            cartItemRepository.save(newCartItem);
            log.info("Da them mon moi vao gio hang: {} - So luong: {}", newCartItem.getMenu().getName(), newCartItem.getQuantity());
        }
        cartRepository.save(cart);

        return Response.builder().statusCode(HttpStatus.OK.value()).message("Them mon vao gio hang thanh cong").build();
    }
    @Override
    public Response<?> incrementItemQuantity(Long menuId, Long userId) {
        log.info("Đã vào hàm tăng số lượng món trong giỏ hàng");
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Test user not found"));

        Cart cart = cartRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new NotFoundException("không tìm thấy giỏ hàng cho người dùng với ID: " + userId));
        CartItem cartItem = cart.getCartItems().stream().filter(item -> item.getMenu().equals(menuId)).findFirst().orElseThrow(()-> new NotFoundException("không tìm thấy món trong giỏ hàng với menuId: " + menuId));
        cartItem.setQuantity(cartItem.getQuantity() + 1);
        cartItem.setSubTotal(cartItem.getMenu().getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity())));
        cartItemRepository.save(cartItem);
        log.info("Đã tăng số lượng món trong giỏ hàng: {} - Số lượng: {}", cartItem.getMenu().getName(), cartItem.getQuantity());
        return Response.builder().statusCode(HttpStatus.OK.value()).message("Tăng số lượng món trong giỏ hàng thành công").build();
    }
    @Override
    public Response<?> decrementItemQuantity(Long menuId, Long userId) {
        log.info("Đã vào hàm giảm số lượng món trong giỏ hàng");
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Test user not found"));

        Cart cart = cartRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new NotFoundException("không tìm thấy giỏ hàng cho người dùng với ID: " + userId));
        CartItem cartItem = cart.getCartItems().stream().filter(item -> item.getMenu().equals(menuId)).findFirst().orElseThrow(()-> new NotFoundException("không tìm thấy món trong giỏ hàng với menuId: " + menuId));
        if(cartItem.getQuantity() > 1){
            cartItem.setQuantity(cartItem.getQuantity() - 1);
            cartItem.setSubTotal(cartItem.getMenu().getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity())));
            cartItemRepository.save(cartItem);
            log.info("Đã giam số lượng món trong giỏ hàng: {} - Số lượng: {}", cartItem.getMenu().getName(), cartItem.getQuantity());
        }else{
            cart.getCartItems().remove(cartItem);
            cartItemRepository.delete(cartItem);
            log.info("Đã xóa món khỏi giỏ hàng: {}", cartItem.getMenu().getName());
        }
        return Response.builder().statusCode(HttpStatus.OK.value()).message("Giảm số lượng món trong giỏ hàng thành công").build();
    }
    @Override
    public Response<?> removeItem(Long cartItemId, Long userId) {
        log.info("Đã vào hàm xóa món khỏi cửa hàng");
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Test user not found"));

        Cart cart = cartRepository.findByUserIdForUpdate(userId).orElseThrow(() -> new NotFoundException("không tìm thấy giỏ hàng cho người dùng với ID: " + userId));
        CartItem cartItem = cartItemRepository.findById(cartItemId).orElseThrow(()-> new NotFoundException("không tìm thấy món trong giỏ hàng với cartItemId: " + cartItemId));
        cart.getCartItems().remove(cartItem);
        cartItemRepository.delete(cartItem);
        log.info("Đã xóa món khỏi giỏ hàng: {}", cartItem.getMenu().getName());
        return Response.builder().statusCode(HttpStatus.OK.value()).message("Xóa món khỏi giỏ hàng thành công").build();

    }
    @Override
    public Response<?> clearCart(Long userId){
        log.info("Đã vào hàm xóa tất cả món khỏi giỏ hàng");
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Test user not found"));
        Cart cart = cartRepository.findByUserIdForUpdate(userId).orElseThrow(() -> new NotFoundException("không tìm thấy giỏ hàng cho người dùng với ID: " + userId));
        cartItemRepository.deleteAll(cart.getCartItems());
        cart.getCartItems().clear();
        cartRepository.save(cart);
        log.info("Đã xóa tất cả món khỏi giỏ hàng của người dùng với ID: {}", userId);
        return Response.builder().statusCode(HttpStatus.OK.value()).message("Xóa tất cả món khỏi giỏ hàng thành công").build();
    }
}
