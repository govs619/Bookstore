package com.project.bookstore.payment.adapter;

import com.project.bookstore.payment.PaymentGateway;
import com.project.bookstore.payment.PaymentResult;
import com.project.bookstore.payment.external.MastercardGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class MastercardPaymentAdapter implements PaymentGateway {

    private final MastercardGateway mastercardGateway;

    @Override
    public PaymentResult pay(BigDecimal amount) {
        log.info("MastercardPaymentAdapter: Initiating payment");
        String status = mastercardGateway.executeMastercardTransaction(amount);

        if (!"APPROVED".equals(status)) {
            log.warn("MastercardPaymentAdapter: Payment failed");
            return PaymentResult.failure("Mastercard payment failed");
        }

        String transactionId = "MC-" + UUID.randomUUID();
        log.info("MastercardPaymentAdapter: Payment successful");

        return PaymentResult.success(transactionId, "Mastercard payment successful");
    }

    @Override
    public PaymentResult refund(String transactionId, BigDecimal amount) {
        String status = mastercardGateway.reverseMastercardTransaction(transactionId, amount);

        if (!"REFUNDED".equals(status)) {
            log.warn("MastercardPaymentAdapter: Refund failed");
            return PaymentResult.failure("Mastercard refund failed");
        }
        log.info("MastercardPaymentAdapter: Refund successful");
        return PaymentResult.success(null, "Mastercard refund successful");
    }
}
