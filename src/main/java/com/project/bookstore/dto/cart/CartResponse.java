package com.project.bookstore.dto.cart;

import java.math.BigDecimal;
import java.util.List;

public record CartResponse(
        Long id,
        List<CartItemResponse> items,
        Integer totalItems,
        BigDecimal totalAmount
) {
    public CartResponse {
        items = List.copyOf(items);
    }
}
