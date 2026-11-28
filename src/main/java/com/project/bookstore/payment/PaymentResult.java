package com.project.bookstore.payment;

public record PaymentResult(
        boolean successful,
        String transactionId,
        String message
) {
    public static PaymentResult success(String transactionId, String message) {
        return new PaymentResult(true, transactionId, message);
    }

    public static PaymentResult failure(String message) {
        return new PaymentResult(false, null, message);
    }
}
