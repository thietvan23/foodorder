package com.haui.FoodApp.payment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PaymentRequest(@NotNull @Positive Long orderId,
                      @NotNull Boolean success) {}
