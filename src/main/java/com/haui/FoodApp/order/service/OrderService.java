package com.haui.FoodApp.order.service;

import com.haui.FoodApp.enums.OrderStatus;
import com.haui.FoodApp.order.dto.OrderDTO;
import com.haui.FoodApp.order.dto.OrderItemDTO;
import com.haui.FoodApp.order.dto.UpdateOrderStatusRequest;
import com.haui.FoodApp.response.Response;
import org.springframework.data.domain.Page;

import java.util.List;

public interface OrderService {
    Response<OrderDTO> placeOrderFromCart();

    Response<OrderDTO> getOrderById(Long id);

    Response<Page<OrderDTO>> getAllOrders(OrderStatus orderStatus, int page, int size);

    Response<List<OrderDTO>> getOrdersOfUser();

    Response<OrderItemDTO> getOrderItemById(Long orderItemId);

    Response<OrderDTO> updateOrderStatus(UpdateOrderStatusRequest request);

    Response<Long> countUniqueCustomers();
}
