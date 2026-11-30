
package com.project.bookstore.service.impl;

import com.project.bookstore.constants.OrderStatus;
import com.project.bookstore.constants.PaymentMethod;
import com.project.bookstore.dto.common.PageResponse;
import com.project.bookstore.dto.order.OrderResponse;
import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.CartEntity;
import com.project.bookstore.entity.CartItemEntity;
import com.project.bookstore.entity.OrderEntity;
import com.project.bookstore.exception.BadRequestException;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.mapper.OrderMapper;
import com.project.bookstore.repository.CartRepository;
import com.project.bookstore.repository.OrderRepository;
import com.project.bookstore.service.OrderService;
import com.project.bookstore.service.model.PlaceOrderResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final OrderMapper orderMapper;
    private final BookLockService bookLockService;
    private final StockValidator stockValidator;
    private final CartPricingCalculator pricingCalculator;
    private final StockAdjuster stockAdjuster;
    private final OrderFactory orderFactory;
    private final OrderPaymentProcessor paymentProcessor;
    private final OrderIdempotencyService idempotencyService;

    @Override
    @Transactional
    public PlaceOrderResult placeOrder(String email, PaymentMethod paymentMethod, String idempotencyKey) {
        log.info("Received checkout request using {}", paymentMethod);
        Optional<PlaceOrderResult> replay = idempotencyService.findReplay(email, idempotencyKey, paymentMethod);

        if (replay.isPresent()) {
            return replay.get();
        }

        CartEntity cart = getLockedCart(email);

        // Recheck after waiting for another checkout transaction.
        return idempotencyService.findReplay(email, idempotencyKey, paymentMethod)
                .orElseGet(() -> executeCheckout(cart, paymentMethod, idempotencyKey));
    }

    private PlaceOrderResult executeCheckout(CartEntity cart, PaymentMethod paymentMethod, String idempotencyKey) {
        validateCartNotEmpty(cart);

        Map<Long, BookEntity> books = bookLockService.lockBooks(cart.getItems().stream()
                .map(item -> item.getBook().getId())
                .toList());

        stockValidator.validateStock(cart, books);

        BigDecimal totalAmount = pricingCalculator.calculateTotalAmount(cart, books);

        String transactionId = paymentProcessor.process(paymentMethod, totalAmount);

        OrderEntity order = orderFactory.create(cart, books, totalAmount, paymentMethod, transactionId, idempotencyKey);
        stockAdjuster.deductStock(order, books);

        OrderEntity savedOrder = orderRepository.save(order);

        clearCart(cart);
        log.info("Order created successfully with id: {}", savedOrder.getId());
        return new PlaceOrderResult(orderMapper.toResponse(savedOrder), false);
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
        log.info("Order id: {} cancelled successfully", orderId);
        return orderMapper.toResponse(order);
    }

    // ---------------- CART ----------------

    private CartEntity getLockedCart(String email) {
        return cartRepository.findByUserEmailForUpdate(email)
                .orElseThrow(() -> new ResourceNotFoundException("Cart not found for authenticated user"));
    }

    private void validateCartNotEmpty(CartEntity cart) {
        if (cart.getItems().isEmpty()) {
            throw new BadRequestException("Cannot place order with an empty cart");
        }
    }

    private void clearCart(CartEntity cart) {
        for (CartItemEntity item : cart.getItems()) {
            item.setCart(null);
        }

        cart.getItems().clear();
        log.info("Cleared cart id: {}", cart.getId());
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
