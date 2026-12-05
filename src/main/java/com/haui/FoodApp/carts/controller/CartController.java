package com.haui.FoodApp.carts.controller;

import com.haui.FoodApp.carts.Service.CartService;
import com.haui.FoodApp.carts.dto.CartDTO;
import com.haui.FoodApp.response.Response;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/cart")
//TODO
public class CartController {

    private final CartService cartService;
    @PostMapping("/items")
    public ResponseEntity<Response<?>> addItemToCart(@RequestBody CartDTO cartDTO) {
        return ResponseEntity.ok(cartService.addItemToCart(cartDTO, 1L));
    }
    @PutMapping("/items/increment/{menuId}")
    public ResponseEntity<Response<?>> incrementItemQuantity(@PathVariable Long menuId){
        return ResponseEntity.ok(cartService.incrementItemQuantity(menuId, 1L));
    }
    @DeleteMapping("/items/{CartItemId}")
    public ResponseEntity<Response<?>> removeItem(@PathVariable Long CartItemId){
        return ResponseEntity.ok(cartService.removeItem(CartItemId, 1L));
    }
    @GetMapping
    public ResponseEntity<Response<CartDTO>> getCart(@RequestParam Long userId){
        return ResponseEntity.ok(cartService.getCart(userId));
    }
    @DeleteMapping
    public ResponseEntity<Response<?>> clearCart(@RequestParam Long userId){
        return ResponseEntity.ok(cartService.clearCart(userId));
    }
}
