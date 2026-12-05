package com.kolu.FoodApp.order.controller;

import com.kolu.FoodApp.enums.OrderStatus;
import com.kolu.FoodApp.order.dto.OrderDTO;
import com.kolu.FoodApp.order.service.OrderService;
import com.kolu.FoodApp.response.Response;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orderService;

    @PostMapping("/checkout")
    public ResponseEntity<Response<?>> checkout() {
        return ResponseEntity.ok(orderService.placeOrderFromCart(1L));
    }
    @GetMapping("/{id}")
    public ResponseEntity<Response<OrderDTO>> getOrderById(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrderById(id, 1L));
    }
    @GetMapping("/my-orders")
    public ResponseEntity<Response<List<OrderDTO>>> getAllOrders() {
        return ResponseEntity.ok(orderService.getOrdersOfUser());
    }
    @GetMapping("/order-item/{id}")
    public ResponseEntity<Response<?>> getOrderItemById(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrderItemById(id));
    }
    @GetMapping("/all")
    public ResponseEntity<Response<Page<OrderDTO>>> getAllOrdersAdmin(
            @RequestParam(required = false, defaultValue = "0") Integer page,
            @RequestParam(required = false, defaultValue = "10") Integer size,
            @RequestParam(required = false) OrderStatus orderStatus){
        return ResponseEntity.ok(orderService.getAllOrders(null, 0, 10));
    }
    @PutMapping("/update")
    public ResponseEntity<Response<?>> updateOrderStatus(@RequestBody OrderDTO orderDTO){
        return ResponseEntity.ok(orderService.updateOrderStatus(orderDTO));
    }
    @GetMapping("/unique-customers")
    public ResponseEntity<Response<Long>> countUniqueCustomers() {
        return ResponseEntity.ok(orderService.countUniqueCustomers());
    }
}
