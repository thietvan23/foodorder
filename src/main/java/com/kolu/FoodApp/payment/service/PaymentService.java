package com.kolu.FoodApp.payment.service;

import com.kolu.FoodApp.response.Response;

import java.util.Map;

public interface PaymentService {
    Response<Map<String, String>> initializePayment(Long orderId, Long userId, String clientIp);
}
