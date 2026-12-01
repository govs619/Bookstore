package com.project.bookstore.service.impl;

import com.project.bookstore.constants.OrderStatus;
import com.project.bookstore.constants.PaymentMethod;
import com.project.bookstore.constants.PaymentStatus;
import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.CartEntity;
import com.project.bookstore.entity.CartItemEntity;
import com.project.bookstore.entity.OrderEntity;
import com.project.bookstore.entity.OrderItemEntity;
import com.project.bookstore.exception.BadRequestException;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.mapper.OrderMapper;
import com.project.bookstore.repository.CartRepository;
import com.project.bookstore.repository.OrderRepository;
import com.project.bookstore.service.model.CheckoutReservation;
import com.project.bookstore.service.model.PlaceOrderResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

/**
 * Short database transactions used by checkout. The payment gateway call happens between
 * {@link #reserve} and {@link #confirm}, outside of any transaction, so no row locks are held during it.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class OrderCheckoutTransactions {

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final OrderMapper orderMapper;
    private final BookLockService bookLockService;
    private final StockValidator stockValidator;
    private final CartPricingCalculator pricingCalculator;
    private final StockAdjuster stockAdjuster;
    private final OrderFactory orderFactory;
    private final OrderIdempotencyService idempotencyService;

    private static final int MAX_PAYMENT_ERROR_LENGTH = 500;

    @Transactional
    public CheckoutReservation reserve(String email, PaymentMethod paymentMethod, String idempotencyKey) {
        Optional<PlaceOrderResult> replay = idempotencyService.findReplay(email, idempotencyKey, paymentMethod);

        if (replay.isPresent()) {
            return CheckoutReservation.replayOf(replay.get());
        }

        CartEntity cart = cartRepository.findByUserEmailForUpdate(email)
                .orElseThrow(() -> new ResourceNotFoundException("Cart not found for authenticated user"));

        // Recheck after waiting for another checkout transaction.
        replay = idempotencyService.findReplay(email, idempotencyKey, paymentMethod);

        if (replay.isPresent()) {
            return CheckoutReservation.replayOf(replay.get());
        }

        if (cart.getItems().isEmpty()) {
            throw new BadRequestException("Cannot place order with an empty cart");
        }

        Map<Long, BookEntity> books = bookLockService.lockBooks(cart.getItems().stream()
                .map(item -> item.getBook().getId())
                .toList());

        stockValidator.validateStock(cart, books);

        BigDecimal totalAmount = pricingCalculator.calculateTotalAmount(cart, books);

        OrderEntity order = orderFactory.createPending(cart, books, totalAmount, paymentMethod, idempotencyKey);
        stockAdjuster.deductStock(order, books);

        OrderEntity saved = orderRepository.save(order);

        clearCart(cart);
        log.info("Reserved pending order id: {}", saved.getId());
        return CheckoutReservation.pending(saved.getId(), totalAmount);
    }

    @Transactional
    public PlaceOrderResult confirm(Long orderId, String transactionId) {
        OrderEntity order = findOrderForUpdate(orderId);

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new IllegalStateException("Order " + orderId + " is not pending and cannot be confirmed");
        }

        order.setStatus(OrderStatus.PLACED);
        order.setPaymentTransactionId(transactionId);
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setPaymentError(null);

        log.info("Order id: {} confirmed", orderId);
        return new PlaceOrderResult(orderMapper.toResponse(order), false);
    }

    @Transactional
    public void release(Long orderId, PaymentStatus paymentStatus, String paymentError) {
        OrderEntity order = findOrderForUpdate(orderId);

        if (order.getStatus() != OrderStatus.PENDING) {
            return;
        }

        CartEntity cart = cartRepository.findByUserEmailForUpdate(order.getUser().getEmail())
                .orElseThrow(() -> new ResourceNotFoundException("Cart not found for authenticated user"));

        Map<Long, BookEntity> books = bookLockService.lockBooks(order.getItems().stream()
                .map(item -> item.getBook().getId())
                .toList());

        stockAdjuster.restoreStock(order, books);
        restoreCartItems(cart, order);

        order.setStatus(OrderStatus.CANCELLED);
        order.setPaymentStatus(paymentStatus);
        order.setPaymentError(truncate(paymentError));
        log.info("Released pending order id: {}", orderId);
    }

    private String truncate(String message) {
        if (message == null || message.length() <= MAX_PAYMENT_ERROR_LENGTH) {
            return message;
        }
        return message.substring(0, MAX_PAYMENT_ERROR_LENGTH);
    }

    private OrderEntity findOrderForUpdate(Long orderId) {
        return orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
    }

    private void clearCart(CartEntity cart) {
        for (CartItemEntity item : cart.getItems()) {
            item.setCart(null);
        }

        cart.getItems().clear();
        log.info("Cleared cart id: {}", cart.getId());
    }

    private void restoreCartItems(CartEntity cart, OrderEntity order) {
        for (OrderItemEntity orderItem : order.getItems()) {
            Long bookId = orderItem.getBook().getId();

            Optional<CartItemEntity> existing = cart.getItems().stream()
                    .filter(item -> item.getBook().getId().equals(bookId))
                    .findFirst();

            if (existing.isPresent()) {
                CartItemEntity item = existing.get();
                item.setQuantity(item.getQuantity() + orderItem.getQuantity());
            } else {
                cart.getItems().add(CartItemEntity.builder()
                        .cart(cart)
                        .book(orderItem.getBook())
                        .quantity(orderItem.getQuantity())
                        .build());
            }
        }
    }
}
