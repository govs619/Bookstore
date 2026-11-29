package com.project.bookstore.service.impl;

import com.project.bookstore.constants.PaymentMethod;
import com.project.bookstore.entity.OrderEntity;
import com.project.bookstore.exception.IdempotencyConflictException;
import com.project.bookstore.mapper.OrderMapper;
import com.project.bookstore.repository.OrderRepository;
import com.project.bookstore.service.model.PlaceOrderResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class OrderIdempotencyService {

    private final OrderRepository orderRepository;
    private final OrderMapper orderMapper;

    public Optional<PlaceOrderResult> findReplay(String email, String idempotencyKey, PaymentMethod paymentMethod) {
        return orderRepository.findByUserEmailAndIdempotencyKey(email, idempotencyKey)
                .map(order -> replayOrder(order, paymentMethod));
    }

    private PlaceOrderResult replayOrder(OrderEntity existingOrder, PaymentMethod paymentMethod) {
        if (existingOrder.getPaymentMethod() != paymentMethod) {
            throw new IdempotencyConflictException("Idempotency key already used with a different payment method");
        }

        log.info("Replaying existing order id: {}", existingOrder.getId());
        return new PlaceOrderResult(orderMapper.toResponse(existingOrder), true);
    }
}
