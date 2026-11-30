package com.project.bookstore.service.impl;

import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.OrderEntity;
import com.project.bookstore.entity.OrderItemEntity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@Slf4j
public class StockAdjuster {

    public void deductStock(BookEntity book, int quantity) {
        book.setStock(book.getStock() - quantity);
        log.info("Deducted {} units of book id: {}", quantity, book.getId());
    }

    public void deductStock(OrderEntity order, Map<Long, BookEntity> books) {
        for (OrderItemEntity item : order.getItems()) {
            deductStock(books.get(item.getBook().getId()), item.getQuantity());
        }
    }

    public void restoreStock(OrderEntity order, Map<Long, BookEntity> books) {
        for (OrderItemEntity item : order.getItems()) {
            BookEntity book = books.get(item.getBook().getId());

            book.setStock(book.getStock() + item.getQuantity());
            log.info("Restored {} units of book id: {}", item.getQuantity(), book.getId());
        }
    }
}
