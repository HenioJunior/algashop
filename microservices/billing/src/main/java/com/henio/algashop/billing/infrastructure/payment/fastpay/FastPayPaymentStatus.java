package com.henio.algashop.billing.infrastructure.payment.fastpay;

public enum FastPayPaymentStatus {
    PENDING,
    PROCESSING,
    FAILED,
    PAID,
    CANCELED,
    REFUNDED
}
