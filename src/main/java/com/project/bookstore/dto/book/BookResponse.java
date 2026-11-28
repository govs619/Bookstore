package com.project.bookstore.dto.book;

import java.math.BigDecimal;

public record BookResponse(
        Long id,
        String title,
        String author,
        String description,
        BigDecimal price,
        Integer stock
) {
}
