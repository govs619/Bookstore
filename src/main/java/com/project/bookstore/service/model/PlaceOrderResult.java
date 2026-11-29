package com.project.bookstore.service.model;

import com.project.bookstore.dto.order.OrderResponse;

public record PlaceOrderResult(
        OrderResponse order,
        boolean replayed
) {}
