package com.haui.FoodApp.payment.service;

import com.haui.FoodApp.payment.dto.PaymentResult;
import com.haui.FoodApp.payment.entity.Payment;
import com.haui.FoodApp.response.Response;

import java.util.List;

public interface PaymentService {
    Payment simulate(Long orderId, boolean success);
    Response<List<PaymentResult>> getAllPayments();
    Response<PaymentResult> getPaymentById(Long id);
}
