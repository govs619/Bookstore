
package com.project.bookstore.service.impl;

import com.project.bookstore.constants.OrderStatus;
import com.project.bookstore.constants.PaymentMethod;
import com.project.bookstore.constants.PaymentStatus;
import com.project.bookstore.dto.common.PageResponse;
import com.project.bookstore.dto.order.OrderResponse;
import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.OrderEntity;
import com.project.bookstore.exception.BadRequestException;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.mapper.OrderMapper;
import com.project.bookstore.repository.OrderRepository;
import com.project.bookstore.service.OrderService;
import com.project.bookstore.service.model.CheckoutReservation;
import com.project.bookstore.service.model.PlaceOrderResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final OrderMapper orderMapper;
    private final BookLockService bookLockService;
    private final StockAdjuster stockAdjuster;
    private final OrderPaymentProcessor paymentProcessor;
    private final OrderCheckoutTransactions checkout;

    /**
     * Runs without a transaction: the gateway is charged between two short transactions
     * (reserve and confirm), so no cart or book row locks are held during the gateway call.
     */
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public PlaceOrderResult placeOrder(String email, PaymentMethod paymentMethod, String idempotencyKey) {
        log.info("Received checkout request using {}", paymentMethod);

        CheckoutReservation reservation = checkout.reserve(email, paymentMethod, idempotencyKey);

        if (reservation.isReplay()) {
            return reservation.replay();
        }

        Long orderId = reservation.orderId();
        BigDecimal totalAmount = reservation.totalAmount();

        String transactionId;
        try {
            transactionId = paymentProcessor.process(paymentMethod, totalAmount);
        } catch (RuntimeException e) {
            releaseQuietly(orderId, PaymentStatus.FAILED, e.getMessage(), e);
            throw e;
        }

        try {
            PlaceOrderResult result = checkout.confirm(orderId, transactionId);
            log.info("Order created successfully with id: {}", orderId);
            return result;
        } catch (RuntimeException e) {
            RuntimeException refundFailure = refundQuietly(paymentMethod, transactionId, totalAmount, e);
            if (refundFailure == null) {
                releaseQuietly(orderId, PaymentStatus.REFUNDED, null, e);
            } else {
                releaseQuietly(orderId, PaymentStatus.REFUND_FAILED, refundFailure.getMessage(), e);
            }
            throw e;
        }
    }

    private RuntimeException refundQuietly(PaymentMethod paymentMethod, String transactionId, BigDecimal amount, RuntimeException cause) {
        try {
            paymentProcessor.refund(paymentMethod, transactionId, amount);
            return null;
        } catch (RuntimeException refundFailure) {
            log.error("Compensating refund failed for transaction {}", transactionId, refundFailure);
            cause.addSuppressed(refundFailure);
            return refundFailure;
        }
    }

    private void releaseQuietly(Long orderId, PaymentStatus paymentStatus, String paymentError, RuntimeException cause) {
        try {
            checkout.release(orderId, paymentStatus, paymentError);
        } catch (RuntimeException releaseFailure) {
            log.error("Failed to release pending order {}", orderId, releaseFailure);
            cause.addSuppressed(releaseFailure);
        }
    }

    @Override
    public PageResponse<OrderResponse> getMyOrders(String email, Pageable pageable) {
        log.info("Fetching orders for authenticated user");
        PageResponse<OrderResponse> orders = PageResponse.from(orderRepository.findByUserEmail(email, pageable), orderMapper::toResponse);
        log.info("Retrieved {} orders", orders.content().size());
        return orders;
    }

    @Override
    public OrderResponse getOrderById(String email, Long orderId) {
        log.info("Fetching order id: {}", orderId);
        OrderEntity order = findOwnedOrder(email, orderId);
        return orderMapper.toResponse(order);
    }

    @Override
    @Transactional
    public OrderResponse cancelOrder(String email, Long orderId) {
        log.info("Cancelling order id: {}", orderId);
        OrderEntity order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));

        validateOrderOwnership(order, email);

        if (order.getStatus() != OrderStatus.PLACED) {
            throw new BadRequestException("Only PLACED orders can be cancelled");
        }

        if (order.getPaymentTransactionId() != null) {
            paymentProcessor.refund(order.getPaymentMethod(), order.getPaymentTransactionId(), order.getTotalAmount());
        }

        Map<Long, BookEntity> books = bookLockService.lockBooks(order.getItems().stream()
                .map(item -> item.getBook().getId())
                .toList());

        stockAdjuster.restoreStock(order, books);

        order.setStatus(OrderStatus.CANCELLED);
        if (order.getPaymentTransactionId() != null) {
            order.setPaymentStatus(PaymentStatus.REFUNDED);
            order.setPaymentError(null);
        }
        log.info("Order id: {} cancelled successfully", orderId);
        return orderMapper.toResponse(order);
    }

    // ---------------- ORDER ----------------

    private OrderEntity findOwnedOrder(String email, Long orderId) {
        OrderEntity order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));

        validateOrderOwnership(order, email);

        return order;
    }

    private void validateOrderOwnership(OrderEntity order, String email) {
        if (!order.getUser().getEmail().equals(email)) {
            throw new ResourceNotFoundException("Order not found with id: " + order.getId());
        }
    }
}
