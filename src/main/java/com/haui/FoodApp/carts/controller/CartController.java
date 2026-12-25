package com.haui.FoodApp.carts.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import com.haui.FoodApp.carts.dto.AddCartItemRequest;
import com.haui.FoodApp.carts.Service.CartService;
import com.haui.FoodApp.carts.dto.CartDTO;
import com.haui.FoodApp.response.Response;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@SecurityRequirement(name = "bearerAuth")
@RequiredArgsConstructor
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;
    @Operation(summary = "Thêm món vào giỏ của mình")
    @PostMapping("/items")
    public ResponseEntity<Response<?>> addItemToCart(@Valid @RequestBody AddCartItemRequest cartDTO) {
        return ResponseEntity.ok(cartService.addItemToCart(cartDTO));
    }
    @Operation(summary = "Tăng số lượng món trong giỏ của mình")
    @PutMapping("/items/increment/{menuId}")
    public ResponseEntity<Response<?>> incrementItemQuantity(@PathVariable Long menuId){
        return ResponseEntity.ok(cartService.incrementItemQuantity(menuId));
    }
    @Operation(summary = "Giảm số lượng món trong giỏ của mình")
    @PutMapping("/items/decrement/{menuId}")
    public ResponseEntity<Response<?>> decrementItemQuantity(@PathVariable Long menuId){
        return ResponseEntity.ok(cartService.decrementItemQuantity(menuId));
    }
    @Operation(summary = "Xóa món khỏi giỏ của mình")
    @DeleteMapping("/items/{cartItemId}")
    public ResponseEntity<Response<?>> removeItem(@PathVariable Long cartItemId){
        return ResponseEntity.ok(cartService.removeItem(cartItemId));
    }
    @Operation(summary = "Xem giỏ của mình")
    @GetMapping
    public ResponseEntity<Response<CartDTO>> getCart(){
        return ResponseEntity.ok(cartService.getCart());
    }
    @Operation(summary = "Làm trống giỏ của mình")
    @DeleteMapping
    public ResponseEntity<Response<?>> clearCart(){
        return ResponseEntity.ok(cartService.clearCart());
    }
}
