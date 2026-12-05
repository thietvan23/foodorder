package com.kolu.FoodApp.payment.dto;

import com.kolu.FoodApp.enums.PaymentStatus;

import java.math.BigDecimal;

public record PaymentResult(Long orderId, String transactionId,
                            BigDecimal amount, PaymentStatus paymentStatus) {}
