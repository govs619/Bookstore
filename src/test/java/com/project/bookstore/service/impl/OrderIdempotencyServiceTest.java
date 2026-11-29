package com.project.bookstore.service.impl;

import com.project.bookstore.constants.OrderStatus;
import com.project.bookstore.constants.PaymentMethod;
import com.project.bookstore.dto.order.OrderResponse;
import com.project.bookstore.entity.OrderEntity;
import com.project.bookstore.exception.IdempotencyConflictException;
import com.project.bookstore.mapper.OrderMapper;
import com.project.bookstore.repository.OrderRepository;
import com.project.bookstore.service.model.PlaceOrderResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderIdempotencyServiceTest {

    private static final String EMAIL = "user@example.com";
    private static final String KEY = "550e8400-e29b-41d4-a716-446655440000";

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderMapper orderMapper;

    @InjectMocks
    private OrderIdempotencyService idempotencyService;

    @Test
    void findReplayShouldReturnEmptyWhenKeyIsNew() {
        when(orderRepository.findByUserEmailAndIdempotencyKey(EMAIL, KEY)).thenReturn(Optional.empty());

        assertTrue(idempotencyService.findReplay(EMAIL, KEY, PaymentMethod.VISA).isEmpty());

        verifyNoInteractions(orderMapper);
    }

    @Test
    void findReplayShouldReturnReplayedResult() {
        OrderEntity order = OrderEntity.builder().id(100L).paymentMethod(PaymentMethod.VISA).build();
        OrderResponse response = new OrderResponse(100L, LocalDateTime.now(), OrderStatus.PLACED,
                BigDecimal.TEN, List.of());

        when(orderRepository.findByUserEmailAndIdempotencyKey(EMAIL, KEY)).thenReturn(Optional.of(order));
        when(orderMapper.toResponse(order)).thenReturn(response);

        PlaceOrderResult result = idempotencyService.findReplay(EMAIL, KEY, PaymentMethod.VISA).orElseThrow();

        assertTrue(result.replayed());
        assertEquals(100L, result.order().id());
    }

    @Test
    void findReplayShouldRejectDifferentPaymentMethod() {
        OrderEntity order = OrderEntity.builder().id(100L).paymentMethod(PaymentMethod.VISA).build();

        when(orderRepository.findByUserEmailAndIdempotencyKey(EMAIL, KEY)).thenReturn(Optional.of(order));

        assertThrows(IdempotencyConflictException.class,
                () -> idempotencyService.findReplay(EMAIL, KEY, PaymentMethod.MASTERCARD));

        verifyNoInteractions(orderMapper);
    }
}
