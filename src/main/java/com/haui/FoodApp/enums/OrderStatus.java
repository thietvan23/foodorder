package com.haui.FoodApp.enums;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum OrderStatus {
    INITIALIZED, CONFIRMED, ON_THE_WAY, DELIVERED, CANCELLED, FAILED;

    // Chỉ nhận tên trạng thái, tránh hiểu số từ JSON là vị trí trong enum.
    @JsonCreator
    public static OrderStatus fromName(String name) {
        return OrderStatus.valueOf(name);
    }
}
