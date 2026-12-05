package com.kolu.FoodApp.carts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.kolu.FoodApp.menu.dto.MenuDTO;
import lombok.Data;

import java.math.BigDecimal;

@Data
@JsonIgnoreProperties(ignoreUnknown = true) //bỏ quan các trường thừa khi client gửi
@JsonInclude(JsonInclude.Include.NON_NULL) // bỏ qua các trường null khi serialize đối tượng thành JSON
public class CartItemDTO {
    private Long id;
    private MenuDTO menu;
    private int quantity;
    private BigDecimal pricePerUnit;
    private BigDecimal subtotal;
}
