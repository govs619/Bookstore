
package com.project.bookstore.payment.adapter;

import com.project.bookstore.payment.PaymentResult;
import com.project.bookstore.payment.external.MastercardGateway;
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
class MastercardPaymentAdapterTest {

    @Mock
    private MastercardGateway mastercardGateway;

    @InjectMocks
    private MastercardPaymentAdapter mastercardPaymentAdapter;

    @Test
    void payShouldReturnSuccessWhenMastercardApproves() {

        BigDecimal amount = BigDecimal.valueOf(1300);

        when(mastercardGateway.executeMastercardTransaction(amount)).thenReturn("APPROVED");

        PaymentResult result = mastercardPaymentAdapter.pay(amount);

        assertTrue(result.successful());
        assertNotNull(result.transactionId());
        assertTrue(result.transactionId().startsWith("MC-"));
        assertEquals("Mastercard payment successful", result.message());

        verify(mastercardGateway).executeMastercardTransaction(amount);
    }

    @Test
    void refundShouldReturnSuccessWhenMastercardRefunds() {

        BigDecimal amount = BigDecimal.valueOf(1300);

        when(mastercardGateway.reverseMastercardTransaction("MC-1", amount)).thenReturn("REFUNDED");

        PaymentResult result = mastercardPaymentAdapter.refund("MC-1", amount);

        assertTrue(result.successful());
        assertEquals("Mastercard refund successful", result.message());

        verify(mastercardGateway).reverseMastercardTransaction("MC-1", amount);
    }

    @Test
    void refundShouldReturnFailureWhenMastercardRejectsRefund() {

        BigDecimal amount = BigDecimal.valueOf(1300);

        when(mastercardGateway.reverseMastercardTransaction("MC-1", amount)).thenReturn("REJECTED");

        PaymentResult result = mastercardPaymentAdapter.refund("MC-1", amount);

        assertFalse(result.successful());
        assertEquals("Mastercard refund failed", result.message());
    }

    @Test
    void payShouldReturnFailureWhenMastercardDeclines() {

        BigDecimal amount = BigDecimal.valueOf(1300);

        when(mastercardGateway.executeMastercardTransaction(amount)).thenReturn("DECLINED");

        PaymentResult result = mastercardPaymentAdapter.pay(amount);

        assertFalse(result.successful());
        assertNull(result.transactionId());
        assertEquals("Mastercard payment failed", result.message());

        verify(mastercardGateway).executeMastercardTransaction(amount);
    }
}
