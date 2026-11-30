package com.project.bookstore.service.impl;

import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.OrderEntity;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class StockAdjuster {

    public void deductStock(BookEntity book, int quantity) {
        throw new UnsupportedOperationException("Not implemented");
    }

    public void restoreStock(OrderEntity order, Map<Long, BookEntity> books) {
        throw new UnsupportedOperationException("Not implemented");
    }
}
