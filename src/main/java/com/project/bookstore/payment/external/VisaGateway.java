
package com.project.bookstore.payment.external;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@Slf4j
public class VisaGateway {

    public boolean makeVisaPayment(BigDecimal amount) {
        log.info("VisaGateway: Processing simulated payment of {}", amount);
        log.info("VisaGateway: Payment processed successfully");
        return true;
    }

    public boolean refundVisaPayment(String transactionId, BigDecimal amount) {
        log.info("VisaGateway: Processing simulated refund of {} for {}", amount, transactionId);
        return true;
    }
}
