package com.project.bookstore.service.impl;

import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.OrderEntity;
import com.project.bookstore.entity.OrderItemEntity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StockAdjusterTest {

    private final StockAdjuster stockAdjuster = new StockAdjuster();

    @Test
    void deductStockShouldDecreaseAvailableStock() {

        BookEntity book = createBook(1L, 10);

        stockAdjuster.deductStock(book, 3);

        assertEquals(7, book.getStock());
    }

    @Test
    void deductStockShouldAllowStockToReachZero() {

        BookEntity book = createBook(1L, 5);

        stockAdjuster.deductStock(book, 5);

        assertEquals(0, book.getStock());
    }

    @Test
    void deductStockShouldDeductOrderInventory() {

        BookEntity book = createBook(1L, 10);
        OrderEntity order = new OrderEntity();
        order.setItems(new ArrayList<>(List.of(createOrderItem(order, book, 3))));

        stockAdjuster.deductStock(order, Map.of(1L, book));

        assertEquals(7, book.getStock());
    }

    @Test
    void deductStockShouldDeductMultipleBooks() {

        BookEntity book1 = createBook(1L, 5);
        BookEntity book2 = createBook(2L, 9);
        OrderEntity order = new OrderEntity();
        order.setItems(new ArrayList<>(List.of(
                createOrderItem(order, book1, 2),
                createOrderItem(order, book2, 4))));

        stockAdjuster.deductStock(order, Map.of(1L, book1, 2L, book2));

        assertEquals(3, book1.getStock());
        assertEquals(5, book2.getStock());
    }

    @Test
    void restoreStockShouldRestoreCancelledOrderInventory() {

        BookEntity book = createBook(1L, 5);
        OrderEntity order = new OrderEntity();
        order.setItems(new ArrayList<>(List.of(createOrderItem(order, book, 3))));

        stockAdjuster.restoreStock(order, Map.of(1L, book));

        assertEquals(8, book.getStock());
    }

    @Test
    void restoreStockShouldRestoreMultipleBooks() {

        BookEntity book1 = createBook(1L, 5);
        BookEntity book2 = createBook(2L, 3);
        OrderEntity order = new OrderEntity();
        order.setItems(new ArrayList<>(List.of(
                createOrderItem(order, book1, 2),
                createOrderItem(order, book2, 4))));

        stockAdjuster.restoreStock(order, Map.of(1L, book1, 2L, book2));

        assertEquals(7, book1.getStock());
        assertEquals(7, book2.getStock());
    }

    private BookEntity createBook(Long id, int stock) {

        BookEntity book = new BookEntity();
        book.setId(id);
        book.setTitle("Book " + id);
        book.setPrice(BigDecimal.valueOf(650));
        book.setStock(stock);

        return book;
    }

    private OrderItemEntity createOrderItem(OrderEntity order, BookEntity book, int quantity) {

        return OrderItemEntity.builder()
                .order(order)
                .book(book)
                .quantity(quantity)
                .unitPrice(book.getPrice())
                .build();
    }
}
