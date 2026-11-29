package com.project.bookstore.service.impl;

import com.project.bookstore.constants.OrderStatus;
import com.project.bookstore.constants.PaymentMethod;
import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.CartEntity;
import com.project.bookstore.entity.CartItemEntity;
import com.project.bookstore.entity.OrderEntity;
import com.project.bookstore.entity.OrderItemEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class OrderFactory {

    private final InventoryService inventoryService;

    public OrderEntity create(CartEntity cart, Map<Long, BookEntity> books, BigDecimal totalAmount,
                              PaymentMethod paymentMethod, String idempotencyKey) {
        OrderEntity order = OrderEntity.builder()
                .user(cart.getUser())
                .orderDate(LocalDateTime.now(ZoneId.of("Asia/Kolkata")))
                .status(OrderStatus.PLACED)
                .totalAmount(totalAmount)
                .paymentMethod(paymentMethod)
                .idempotencyKey(idempotencyKey)
                .build();

        for (CartItemEntity cartItem : cart.getItems()) {
            BookEntity book = books.get(cartItem.getBook().getId());

            int quantity = cartItem.getQuantity();

            inventoryService.deductStock(book, quantity);

            order.getItems().add(OrderItemEntity.builder()
                    .order(order)
                    .book(book)
                    .quantity(quantity)
                    .unitPrice(book.getPrice())
                    .build());
        }

        return order;
    }
}
