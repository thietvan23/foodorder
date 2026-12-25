package com.haui.FoodApp.payment.dto;

import com.haui.FoodApp.enums.PaymentStatus;

import java.math.BigDecimal;

public record PaymentResult(Long orderId, String transactionId,
                            BigDecimal amount, PaymentStatus paymentStatus, Long paymentId) {}
