package com.project.bookstore.dto.order;

import com.project.bookstore.constants.PaymentMethod;
import jakarta.validation.constraints.NotNull;

public record PlaceOrderRequest(

        @NotNull(message = "Payment method is required")
        PaymentMethod paymentMethod

) {
}
