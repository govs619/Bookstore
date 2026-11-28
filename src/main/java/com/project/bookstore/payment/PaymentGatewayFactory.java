package com.project.bookstore.payment;

import com.project.bookstore.constants.PaymentMethod;
import com.project.bookstore.payment.adapter.VisaPaymentAdapter;
import com.project.bookstore.payment.adapter.MastercardPaymentAdapter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PaymentGatewayFactory {

    private final VisaPaymentAdapter visaPaymentAdapter;
    private final MastercardPaymentAdapter mastercardPaymentAdapter;

    public PaymentGateway getGateway(PaymentMethod paymentMethod) {
        if (paymentMethod == null) {throw new IllegalArgumentException("Payment method cannot be null");}
        
        return switch (paymentMethod) {
            case VISA -> visaPaymentAdapter;
            case MASTERCARD -> mastercardPaymentAdapter;
        };
    }
}
