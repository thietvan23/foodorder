package com.haui.FoodApp.carts.Service;

import com.haui.FoodApp.carts.dto.AddCartItemRequest;
import com.haui.FoodApp.carts.dto.CartDTO;
import com.haui.FoodApp.response.Response;

public interface CartService {

    Response<CartDTO> getCart();

    Response<Void> addItemToCart(AddCartItemRequest request);

    Response<Void> incrementItemQuantity(Long menuId);

    Response<Void> decrementItemQuantity(Long menuId);

    Response<Void> removeItem(Long cartItemId);

    Response<Void> clearCart();
}
