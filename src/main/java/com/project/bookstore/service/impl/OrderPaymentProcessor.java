package com.project.bookstore.service.impl;

import com.project.bookstore.constants.PaymentMethod;
import com.project.bookstore.exception.PaymentFailedException;
import com.project.bookstore.payment.PaymentGateway;
import com.project.bookstore.payment.PaymentGatewayFactory;
import com.project.bookstore.payment.PaymentResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@Slf4j
@RequiredArgsConstructor
public class OrderPaymentProcessor {

    private final PaymentGatewayFactory paymentGatewayFactory;

    public void process(PaymentMethod paymentMethod, BigDecimal amount) {
        PaymentGateway gateway = paymentGatewayFactory.getGateway(paymentMethod);

        log.info("Processing simulated payment of {} using {}", amount, paymentMethod);
        PaymentResult result = gateway.pay(amount);

        if (!result.successful()) {
            throw new PaymentFailedException(result.message());
        }

        log.info("Simulated payment successful. Transaction: {}", result.transactionId());
    }
}
