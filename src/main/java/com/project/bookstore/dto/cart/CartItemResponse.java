package com.project.bookstore.dto.cart;

import java.math.BigDecimal;

public record CartItemResponse(
        Long id,
        Long bookId,
        String bookTitle,
        BigDecimal unitPrice,
        Integer quantity,
        BigDecimal subtotal
) {
}
