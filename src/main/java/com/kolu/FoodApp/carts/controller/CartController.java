package com.kolu.FoodApp.carts.controller;

import com.kolu.FoodApp.carts.Service.CartService;
import com.kolu.FoodApp.carts.dto.CartDTO;
import com.kolu.FoodApp.carts.entity.CartItem;
import com.kolu.FoodApp.response.Response;
import io.swagger.v3.oas.annotations.Parameter;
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
