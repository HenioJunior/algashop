package com.henio.algashop.billing.infrastructure.payment.fastpay;


import com.henio.algashop.billing.domain.model.invoice.PaymentMethod;
import com.henio.algashop.billing.domain.model.invoice.payment.PaymentStatus;

public class FastPayEnumConverter {

    public static PaymentMethod convert(FastPayPaymentMethod method) {
        return switch (method) {
            case CREDIT -> PaymentMethod.CREDIT_CARD;
            case GATEWAY_BALANCE -> PaymentMethod.GATEWAY_BALANCE;
        };
    }

    public static PaymentStatus convert(FastPayPaymentStatus status) {
        return switch (status) {
            case PENDING -> PaymentStatus.PENDING;
            case PROCESSING -> PaymentStatus.PROCESSING;
            case FAILED, CANCELED -> PaymentStatus.FAILED;
            case PAID -> PaymentStatus.PAID;
            case REFUNDED -> PaymentStatus.REFUNDED;
        };
    }
}
