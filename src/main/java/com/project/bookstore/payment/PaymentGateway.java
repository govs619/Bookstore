package com.project.bookstore.payment;

import java.math.BigDecimal;

public interface PaymentGateway {
    PaymentResult pay(BigDecimal amount);

    PaymentResult refund(String transactionId, BigDecimal amount);
}
