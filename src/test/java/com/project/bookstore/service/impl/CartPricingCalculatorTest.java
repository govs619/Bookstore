package com.project.bookstore.service.impl;

import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.CartEntity;
import com.project.bookstore.entity.CartItemEntity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CartPricingCalculatorTest {

    private final CartPricingCalculator calculator = new CartPricingCalculator();

    @Test
    void calculateTotalAmountShouldCalculateMultipleBooks() {

        BookEntity book1 = createBook(1L, 500);
        BookEntity book2 = createBook(2L, 700);

        CartEntity cart = new CartEntity();
        cart.setItems(new ArrayList<>(List.of(
                createCartItem(cart, book1, 2),
                createCartItem(cart, book2, 3))));

        BigDecimal total = calculator.calculateTotalAmount(cart, Map.of(1L, book1, 2L, book2));

        // (500 * 2) + (700 * 3) = 3100
        assertEquals(0, BigDecimal.valueOf(3100).compareTo(total));
    }

    @Test
    void calculateTotalAmountShouldReturnZeroForEmptyCart() {

        CartEntity cart = new CartEntity();
        cart.setItems(new ArrayList<>());

        BigDecimal total = calculator.calculateTotalAmount(cart, Map.of());

        assertEquals(0, BigDecimal.ZERO.compareTo(total));
    }

    private BookEntity createBook(Long id, int price) {

        BookEntity book = new BookEntity();
        book.setId(id);
        book.setTitle("Book " + id);
        book.setPrice(BigDecimal.valueOf(price));
        book.setStock(10);

        return book;
    }

    private CartItemEntity createCartItem(CartEntity cart, BookEntity book, int quantity) {

        return CartItemEntity.builder()
                .cart(cart)
                .book(book)
                .quantity(quantity)
                .build();
    }
}
