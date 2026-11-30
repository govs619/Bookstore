
package com.project.bookstore.payment.external;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@Slf4j
public class MastercardGateway {

    public String executeMastercardTransaction(BigDecimal amount) {
        log.info("MastercardGateway: Processing simulated transaction of {}", amount);

        log.info("MastercardGateway: Transaction approved");

        return "APPROVED";
    }

    public String reverseMastercardTransaction(String transactionId, BigDecimal amount) {
        log.info("MastercardGateway: Processing simulated reversal of {} for {}", amount, transactionId);
        return "REFUNDED";
    }
}
