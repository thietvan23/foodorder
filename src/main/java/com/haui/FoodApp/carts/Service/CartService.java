package com.haui.FoodApp.carts.Service;


import com.haui.FoodApp.carts.dto.CartDTO;
import com.haui.FoodApp.response.Response;

public interface CartService {
    //TODO: xóa userid khi đã có security
    Response<CartDTO> getCart(Long userId);
    Response<?> addItemToCart(CartDTO cartDTO, Long userId);
    Response<?> incrementItemQuantity(Long menuId, Long userId);
    Response<?> decrementItemQuantity(Long menuId, Long userId);
    Response<?> removeItem(Long cartItemId, Long userId);
    Response<?> clearCart(Long userId);
}
