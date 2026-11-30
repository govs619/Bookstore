package com.project.bookstore.service.impl;

import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.CartEntity;
import com.project.bookstore.entity.CartItemEntity;
import com.project.bookstore.exception.InsufficientStockException;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class StockValidator {

    public void validateStock(CartEntity cart, Map<Long, BookEntity> books) {
        for (CartItemEntity item : cart.getItems()) {
            BookEntity book = books.get(item.getBook().getId());

            if (book.getStock() < item.getQuantity()) {
                throw new InsufficientStockException("Insufficient stock for book id: " + book.getId() + ". Available: " + book.getStock() + ", Requested: " + item.getQuantity());
            }
        }
    }
}
