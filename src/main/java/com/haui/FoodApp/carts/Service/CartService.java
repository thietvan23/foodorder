package com.haui.FoodApp.carts.Service;


import com.haui.FoodApp.carts.dto.AddCartItemRequest;
import com.haui.FoodApp.carts.dto.CartDTO;
import com.haui.FoodApp.response.Response;

public interface CartService {
    Response<CartDTO> getCart();
    Response<?> addItemToCart(AddCartItemRequest cartDTO);
    Response<?> incrementItemQuantity(Long menuId);
    Response<?> decrementItemQuantity(Long menuId);
    Response<?> removeItem(Long cartItemId);
    Response<?> clearCart();
}
