package com.project.bookstore.service;

import com.project.bookstore.constants.PaymentMethod;
import com.project.bookstore.dto.order.OrderResponse;
import com.project.bookstore.service.model.PlaceOrderResult;

import com.project.bookstore.dto.common.PageResponse;
import org.springframework.data.domain.Pageable;

public interface OrderService {

    PlaceOrderResult placeOrder(String email, PaymentMethod paymentMethod, String idempotencyKey);

    PageResponse<OrderResponse> getMyOrders(String email, Pageable pageable);

    OrderResponse getOrderById(String email, Long orderId);

    OrderResponse cancelOrder(String email, Long orderId);
}
