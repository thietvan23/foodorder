package com.haui.FoodApp.review.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReviewDTO {

    private Long id;

    private Long orderId;

    private Long menuId;

    private String username;

    @NotNull(message = "Điểm đánh giá không được để trống")
    @Min(value = 1, message = "Điểm đánh giá thấp nhất là 1")
    @Max(value = 10, message = "Điểm đánh giá cao nhất là 10")
    private Integer rating;

    @Size(max = 500, message = "Nhận xét không được vượt quá 500 ký tự")
    private String comment;

    private LocalDateTime createdAt;

    private String menuName;

    // Không để Jackson cắt phần thập phân của mã đơn, mã món hoặc điểm.
    @JsonSetter("orderId")
    private void readOrderId(BigDecimal value) {
        orderId = value == null ? null : value.longValueExact();
    }

    @JsonSetter("menuId")
    private void readMenuId(BigDecimal value) {
        menuId = value == null ? null : value.longValueExact();
    }

    @JsonSetter("rating")
    private void readRating(BigDecimal value) {
        rating = value == null ? null : value.intValueExact();
    }
}
