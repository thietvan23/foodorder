package com.haui.FoodApp.carts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true) //bỏ quan các trường thừa khi client gửi
public class CartDTO {
    private Long id;
    List<CartItemDTO> cartItems;
    private Long menuId;
    private long quantity;
    private BigDecimal totalAmount;
}
