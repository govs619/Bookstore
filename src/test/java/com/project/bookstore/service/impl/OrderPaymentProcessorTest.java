package com.project.bookstore.service.impl;

import com.project.bookstore.constants.PaymentMethod;
import com.project.bookstore.exception.PaymentFailedException;
import com.project.bookstore.payment.PaymentGateway;
import com.project.bookstore.payment.PaymentGatewayFactory;
import com.project.bookstore.payment.PaymentResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderPaymentProcessorTest {

    private static final BigDecimal AMOUNT = BigDecimal.valueOf(1300);

    @Mock
    private PaymentGatewayFactory paymentGatewayFactory;

    @Mock
    private PaymentGateway paymentGateway;

    @InjectMocks
    private OrderPaymentProcessor processor;

    @Test
    void processShouldChargeSelectedGateway() {
        when(paymentGatewayFactory.getGateway(PaymentMethod.VISA)).thenReturn(paymentGateway);
        when(paymentGateway.pay(AMOUNT)).thenReturn(PaymentResult.success("TXN-1", "Success"));

        assertDoesNotThrow(() -> processor.process(PaymentMethod.VISA, AMOUNT));

        verify(paymentGateway).pay(AMOUNT);
    }

    @Test
    void processShouldReturnTransactionId() {
        when(paymentGatewayFactory.getGateway(PaymentMethod.VISA)).thenReturn(paymentGateway);
        when(paymentGateway.pay(AMOUNT)).thenReturn(PaymentResult.success("TXN-1", "Success"));

        assertEquals("TXN-1", processor.process(PaymentMethod.VISA, AMOUNT));
    }

    @Test
    void refundShouldReverseChargeOnSelectedGateway() {
        when(paymentGatewayFactory.getGateway(PaymentMethod.MASTERCARD)).thenReturn(paymentGateway);
        when(paymentGateway.refund("TXN-1", AMOUNT)).thenReturn(PaymentResult.success(null, "Refunded"));

        assertDoesNotThrow(() -> processor.refund(PaymentMethod.MASTERCARD, "TXN-1", AMOUNT));

        verify(paymentGateway).refund("TXN-1", AMOUNT);
    }

    @Test
    void refundShouldThrowWhenGatewayRejectsRefund() {
        when(paymentGatewayFactory.getGateway(PaymentMethod.VISA)).thenReturn(paymentGateway);
        when(paymentGateway.refund("TXN-1", AMOUNT)).thenReturn(PaymentResult.failure("Refund declined"));

        PaymentFailedException ex = assertThrows(PaymentFailedException.class,
                () -> processor.refund(PaymentMethod.VISA, "TXN-1", AMOUNT));

        assertEquals("Refund declined", ex.getMessage());
    }

    @Test
    void processShouldThrowWhenPaymentFails() {
        when(paymentGatewayFactory.getGateway(PaymentMethod.VISA)).thenReturn(paymentGateway);
        when(paymentGateway.pay(AMOUNT)).thenReturn(PaymentResult.failure("Payment declined"));

        PaymentFailedException ex = assertThrows(PaymentFailedException.class,
                () -> processor.process(PaymentMethod.VISA, AMOUNT));

        assertEquals("Payment declined", ex.getMessage());
    }
}
