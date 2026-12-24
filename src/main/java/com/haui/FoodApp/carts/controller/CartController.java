package com.haui.FoodApp.carts.controller;

import com.haui.FoodApp.carts.Service.CartService;
import com.haui.FoodApp.carts.dto.AddCartItemRequest;
import com.haui.FoodApp.carts.dto.CartDTO;
import com.haui.FoodApp.response.Response;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@SecurityRequirement(name = "bearerAuth")
@RequiredArgsConstructor
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    @Operation(summary = "Thêm món vào giỏ của mình")
    @PostMapping("/items")
    public ResponseEntity<Response<Void>> addItemToCart(
            @Valid @RequestBody AddCartItemRequest request) {
        return ResponseEntity.ok(cartService.addItemToCart(request));
    }

    @Operation(summary = "Tăng số lượng món trong giỏ của mình")
    @PutMapping("/items/increment/{menuId}")
    public ResponseEntity<Response<Void>> incrementItemQuantity(@PathVariable Long menuId) {
        return ResponseEntity.ok(cartService.incrementItemQuantity(menuId));
    }

    @Operation(summary = "Giảm số lượng món trong giỏ của mình")
    @PutMapping("/items/decrement/{menuId}")
    public ResponseEntity<Response<Void>> decrementItemQuantity(@PathVariable Long menuId) {
        return ResponseEntity.ok(cartService.decrementItemQuantity(menuId));
    }

    @Operation(summary = "Xóa món khỏi giỏ của mình")
    @DeleteMapping("/items/{cartItemId}")
    public ResponseEntity<Response<Void>> removeItem(@PathVariable Long cartItemId) {
        return ResponseEntity.ok(cartService.removeItem(cartItemId));
    }

    @Operation(summary = "Xem giỏ của mình")
    @GetMapping
    public ResponseEntity<Response<CartDTO>> getCart() {
        return ResponseEntity.ok(cartService.getCart());
    }

    @Operation(summary = "Làm trống giỏ của mình")
    @DeleteMapping
    public ResponseEntity<Response<Void>> clearCart() {
        return ResponseEntity.ok(cartService.clearCart());
    }
}
