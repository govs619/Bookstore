package com.project.bookstore.service.impl;

import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.CartEntity;
import com.project.bookstore.entity.CartItemEntity;
import com.project.bookstore.exception.InsufficientStockException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StockValidatorTest {

    private final StockValidator stockValidator = new StockValidator();

    @Test
    void validateStockShouldPassWhenStockIsAvailable() {

        BookEntity book = createBook(1L, 10);
        CartEntity cart = createCart(book, 3);

        assertDoesNotThrow(() -> stockValidator.validateStock(cart, Map.of(1L, book)));

        assertEquals(10, book.getStock());
    }

    @Test
    void validateStockShouldAllowExactAvailableQuantity() {

        BookEntity book = createBook(1L, 5);
        CartEntity cart = createCart(book, 5);

        assertDoesNotThrow(() -> stockValidator.validateStock(cart, Map.of(1L, book)));
    }

    @Test
    void validateStockShouldThrowWhenStockIsInsufficient() {

        BookEntity book = createBook(1L, 2);
        CartEntity cart = createCart(book, 5);
        Map<Long, BookEntity> books = Map.of(1L, book);

        assertThrows(InsufficientStockException.class, () -> stockValidator.validateStock(cart, books));

        assertEquals(2, book.getStock());
    }

    private BookEntity createBook(Long id, int stock) {

        BookEntity book = new BookEntity();
        book.setId(id);
        book.setTitle("Book " + id);
        book.setPrice(BigDecimal.valueOf(650));
        book.setStock(stock);

        return book;
    }

    private CartEntity createCart(BookEntity book, int quantity) {

        CartEntity cart = new CartEntity();

        cart.setItems(new ArrayList<>(List.of(CartItemEntity.builder()
                .cart(cart)
                .book(book)
                .quantity(quantity)
                .build())));

        return cart;
    }
}
