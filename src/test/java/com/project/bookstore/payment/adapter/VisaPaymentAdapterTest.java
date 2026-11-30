
package com.project.bookstore.payment.adapter;

import com.project.bookstore.payment.PaymentResult;
import com.project.bookstore.payment.external.VisaGateway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VisaPaymentAdapterTest {

    @Mock
    private VisaGateway visaGateway;

    @InjectMocks
    private VisaPaymentAdapter visaPaymentAdapter;

    @Test
    void payShouldReturnSuccessfulResultWhenVisaApproves() {
        BigDecimal amount = BigDecimal.valueOf(1300);

        when(visaGateway.makeVisaPayment(amount)).thenReturn(true);

        PaymentResult result = visaPaymentAdapter.pay(amount);

        assertTrue(result.successful());
        assertNotNull(result.transactionId());
        assertTrue(result.transactionId().startsWith("VISA-"));
        assertEquals("Visa payment successful", result.message());

        verify(visaGateway).makeVisaPayment(amount);
    }

    @Test
    void payShouldReturnFailedResultWhenVisaDeclines() {
        BigDecimal amount = BigDecimal.valueOf(1300);

        when(visaGateway.makeVisaPayment(amount)).thenReturn(false);

        PaymentResult result = visaPaymentAdapter.pay(amount);

        assertFalse(result.successful());
        assertEquals("Visa payment failed", result.message());
        assertNull(result.transactionId());

        verify(visaGateway).makeVisaPayment(amount);
    }

    @Test
    void refundShouldReturnSuccessWhenVisaApprovesRefund() {
        BigDecimal amount = BigDecimal.valueOf(1300);

        when(visaGateway.refundVisaPayment("VISA-1", amount)).thenReturn(true);

        PaymentResult result = visaPaymentAdapter.refund("VISA-1", amount);

        assertTrue(result.successful());
        assertEquals("Visa refund successful", result.message());

        verify(visaGateway).refundVisaPayment("VISA-1", amount);
    }

    @Test
    void refundShouldReturnFailureWhenVisaRejectsRefund() {
        BigDecimal amount = BigDecimal.valueOf(1300);

        when(visaGateway.refundVisaPayment("VISA-1", amount)).thenReturn(false);

        PaymentResult result = visaPaymentAdapter.refund("VISA-1", amount);

        assertFalse(result.successful());
        assertEquals("Visa refund failed", result.message());
    }

    @Test
    void payShouldPassCorrectAmountToVisaGateway() {
        BigDecimal amount = BigDecimal.valueOf(999);

        when(visaGateway.makeVisaPayment(amount)).thenReturn(true);

        visaPaymentAdapter.pay(amount);

        verify(visaGateway).makeVisaPayment(amount);
    }
}
