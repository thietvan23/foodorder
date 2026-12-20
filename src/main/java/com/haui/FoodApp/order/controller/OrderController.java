package com.haui.FoodApp.order.controller;

import com.haui.FoodApp.enums.OrderStatus;
import com.haui.FoodApp.order.dto.OrderDTO;
import com.haui.FoodApp.order.dto.OrderItemDTO;
import com.haui.FoodApp.order.dto.UpdateOrderStatusRequest;
import com.haui.FoodApp.order.service.OrderService;
import com.haui.FoodApp.response.Response;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@SecurityRequirement(name = "bearerAuth")
@RequiredArgsConstructor
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orderService;

    @Operation(summary = "Đặt hàng từ giỏ của mình (USER)")
    @PostMapping("/checkout")
    @PreAuthorize("hasAuthority('USER')")
    public ResponseEntity<Response<OrderDTO>> checkout() {
        return ResponseEntity.ok(orderService.placeOrderFromCart());
    }

    @Operation(summary = "Xem đơn (chủ đơn hoặc ADMIN)")
    @GetMapping("/{id}")
    public ResponseEntity<Response<OrderDTO>> getOrderById(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrderById(id));
    }

    @Operation(summary = "Liệt kê đơn của mình")
    @GetMapping("/my-orders")
    public ResponseEntity<Response<List<OrderDTO>>> getAllOrders() {
        return ResponseEntity.ok(orderService.getOrdersOfUser());
    }

    @Operation(summary = "Xem chi tiết món trong đơn (chủ đơn hoặc ADMIN)")
    @GetMapping("/order-item/{id}")
    public ResponseEntity<Response<OrderItemDTO>> getOrderItemById(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrderItemById(id));
    }

    @Operation(summary = "Xem tất cả đơn (ADMIN)")
    @GetMapping("/all")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<Response<Page<OrderDTO>>> getAllOrdersAdmin(
            @RequestParam(required = false, defaultValue = "0") @Min(0) Integer page,
            @RequestParam(required = false, defaultValue = "10") @Min(1) @Max(100) Integer size,
            @RequestParam(required = false) OrderStatus orderStatus) {
        return ResponseEntity.ok(orderService.getAllOrders(orderStatus, page, size));
    }

    @Operation(summary = "Cập nhật trạng thái đơn (ADMIN)")
    @PutMapping("/update")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<Response<OrderDTO>> updateOrderStatus(
            @Valid @RequestBody UpdateOrderStatusRequest request) {
        return ResponseEntity.ok(orderService.updateOrderStatus(request));
    }

    @Operation(summary = "Đếm khách hàng đã đặt đơn (ADMIN)")
    @GetMapping("/unique-customers")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<Response<Long>> countUniqueCustomers() {
        return ResponseEntity.ok(orderService.countUniqueCustomers());
    }
}
