package com.kolu.FoodApp.order.service;

import com.kolu.FoodApp.enums.OrderStatus;
import com.kolu.FoodApp.order.dto.OrderDTO;
import com.kolu.FoodApp.response.Response;
import org.springframework.data.domain.Page;

import java.util.List;

public interface OrderService {
    Response<?> placeOrderFromCart(Long userId);
    Response<OrderDTO> getOrderById(Long id, Long userId);
    Response<Page<OrderDTO>> getAllOrders(OrderStatus orderStatus, int page, int size);
    Response<List<OrderDTO>> getOrdersOfUser();
    Response<?> getOrderItemById(Long orderItemId);
    Response<?> updateOrderStatus(OrderDTO orderDTO);
    Response<Long> countUniqueCustomers();

}
