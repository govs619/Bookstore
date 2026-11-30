package com.project.bookstore.service.model;

import java.math.BigDecimal;

public record CheckoutReservation(
        PlaceOrderResult replay,
        Long orderId,
        BigDecimal totalAmount
) {

    public static CheckoutReservation pending(Long orderId, BigDecimal totalAmount) {
        return new CheckoutReservation(null, orderId, totalAmount);
    }

    public static CheckoutReservation replayOf(PlaceOrderResult replay) {
        return new CheckoutReservation(replay, null, null);
    }

    public boolean isReplay() {
        return replay != null;
    }
}
