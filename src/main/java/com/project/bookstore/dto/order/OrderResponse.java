package com.project.bookstore.dto.order;

import com.project.bookstore.constants.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
        Long id,
        LocalDateTime orderDate,
        OrderStatus status,
        BigDecimal totalAmount,
        List<OrderItemResponse> items
) {
    public OrderResponse {
        items = List.copyOf(items);
    }
}
