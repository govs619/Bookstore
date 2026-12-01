package com.project.bookstore.service.impl;

import com.project.bookstore.constants.OrderStatus;
import com.project.bookstore.constants.PaymentMethod;
import com.project.bookstore.constants.PaymentStatus;
import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.CartEntity;
import com.project.bookstore.entity.CartItemEntity;
import com.project.bookstore.entity.OrderEntity;
import com.project.bookstore.entity.UserEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

@ExtendWith(MockitoExtension.class)
class OrderFactoryTest {

    private static final BigDecimal PRICE = BigDecimal.valueOf(650);
    private static final BigDecimal TOTAL = BigDecimal.valueOf(1300);

    private OrderFactory orderFactory;

    @BeforeEach
    void setUp() {
        orderFactory = new OrderFactory("Asia/Kolkata");
    }

    @Test
    void createPendingShouldBuildPendingOrderWithItemsAndNoTransactionId() {
        UserEntity user = new UserEntity();
        user.setEmail("user@example.com");

        BookEntity book = new BookEntity();
        book.setId(1L);
        book.setPrice(PRICE);
        book.setStock(10);

        CartEntity cart = CartEntity.builder().id(10L).user(user).build();
        cart.getItems().add(CartItemEntity.builder().id(20L).book(book).cart(cart).quantity(2).build());

        OrderEntity order = orderFactory.createPending(cart, Map.of(1L, book), TOTAL, PaymentMethod.VISA, "key-1");

        assertSame(user, order.getUser());
        assertNull(order.getPaymentTransactionId());
        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(PaymentStatus.PENDING, order.getPaymentStatus());
        assertNull(order.getPaymentError());
        assertEquals(PaymentMethod.VISA, order.getPaymentMethod());
        assertEquals("key-1", order.getIdempotencyKey());
        assertEquals(0, TOTAL.compareTo(order.getTotalAmount()));
        assertNotNull(order.getOrderDate());

        assertEquals(1, order.getItems().size());
        assertSame(book, order.getItems().get(0).getBook());
        assertSame(order, order.getItems().get(0).getOrder());
        assertEquals(2, order.getItems().get(0).getQuantity());
        assertEquals(0, PRICE.compareTo(order.getItems().get(0).getUnitPrice()));
    }

    @Test
    void createPendingShouldNotChangeBookStock() {
        BookEntity book = new BookEntity();
        book.setId(1L);
        book.setPrice(PRICE);
        book.setStock(10);

        CartEntity cart = CartEntity.builder().id(10L).user(new UserEntity()).build();
        cart.getItems().add(CartItemEntity.builder().id(20L).book(book).cart(cart).quantity(2).build());

        orderFactory.createPending(cart, Map.of(1L, book), TOTAL, PaymentMethod.VISA, "key-1");

        assertEquals(10, book.getStock());
    }
}
