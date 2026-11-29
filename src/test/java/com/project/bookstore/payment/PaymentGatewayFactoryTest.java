
package com.project.bookstore.payment;

import com.project.bookstore.constants.PaymentMethod;
import com.project.bookstore.payment.adapter.MastercardPaymentAdapter;
import com.project.bookstore.payment.adapter.VisaPaymentAdapter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(MockitoExtension.class)
class PaymentGatewayFactoryTest {

    @Mock
    private VisaPaymentAdapter visaPaymentAdapter;

    @Mock
    private MastercardPaymentAdapter mastercardPaymentAdapter;

    @InjectMocks
    private PaymentGatewayFactory paymentGatewayFactory;

    @Test
    void getGatewayShouldReturnVisaAdapter() {
        PaymentGateway gateway = paymentGatewayFactory.getGateway(PaymentMethod.VISA);

        assertSame(visaPaymentAdapter, gateway);
    }

    @Test
    void getGatewayShouldReturnMastercardAdapter() {
        PaymentGateway gateway = paymentGatewayFactory.getGateway(PaymentMethod.MASTERCARD);

        assertSame(mastercardPaymentAdapter, gateway);
    }

    @Test
    void getGatewayShouldThrowExceptionForNullPaymentMethod() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> paymentGatewayFactory.getGateway(null));

        assertEquals("Payment method cannot be null", exception.getMessage());
    }
}
