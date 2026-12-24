package com.haui.FoodApp.carts.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class AddCartItemRequest {

    @NotNull(message = "Mã món ăn không được để trống")
    @Positive(message = "Mã món ăn phải lớn hơn 0")
    private Long menuId;

    @PositiveOrZero(message = "Số lượng không được nhỏ hơn 0")
    private Integer quantity;

    // Không để Jackson cắt phần thập phân của mã món hoặc biến -0.5 thành 0.
    @JsonSetter("menuId")
    private void readMenuId(BigDecimal value) {
        menuId = value == null ? null : value.longValueExact();
    }

    @JsonSetter("quantity")
    private void readQuantity(BigDecimal value) {
        quantity = value == null ? null : value.intValueExact();
    }
}
