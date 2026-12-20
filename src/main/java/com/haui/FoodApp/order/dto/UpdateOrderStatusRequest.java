package com.haui.FoodApp.order.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.haui.FoodApp.enums.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class UpdateOrderStatusRequest {

    @NotNull(message = "Mã đơn hàng không được để trống")
    @Positive(message = "Mã đơn hàng phải lớn hơn 0")
    private Long id;

    @NotNull(message = "Trạng thái không được để trống")
    private OrderStatus orderStatus;

    // Từ chối mã có phần lẻ để tránh cập nhật nhầm đơn hàng.
    @JsonSetter("id")
    private void readId(BigDecimal value) {
        id = value == null ? null : value.longValueExact();
    }
}
