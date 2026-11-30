package com.project.bookstore.payment.adapter;

import com.project.bookstore.payment.PaymentGateway;
import com.project.bookstore.payment.PaymentResult;
import com.project.bookstore.payment.external.VisaGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class VisaPaymentAdapter implements PaymentGateway {

    private final VisaGateway visaGateway;

    @Override
    public PaymentResult pay(BigDecimal amount) {
        log.info("VisaPaymentAdapter: Initiating payment");
        boolean success = visaGateway.makeVisaPayment(amount);

        if (!success) {
            log.warn("VisaPaymentAdapter: Payment failed");
            return PaymentResult.failure("Visa payment failed");
        }
        String transactionId = "VISA-" + UUID.randomUUID();
        log.info("VisaPaymentAdapter: Payment successful");
        return PaymentResult.success(transactionId, "Visa payment successful");
    }

    @Override
    public PaymentResult refund(String transactionId, BigDecimal amount) {
        if (!visaGateway.refundVisaPayment(transactionId, amount)) {
            log.warn("VisaPaymentAdapter: Refund failed");
            return PaymentResult.failure("Visa refund failed");
        }
        log.info("VisaPaymentAdapter: Refund successful");
        return PaymentResult.success(null, "Visa refund successful");
    }
}
