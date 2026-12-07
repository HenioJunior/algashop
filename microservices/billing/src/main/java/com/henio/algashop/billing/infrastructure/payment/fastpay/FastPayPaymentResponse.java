package com.henio.algashop.billing.infrastructure.payment.fastpay;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class FastPayPaymentResponse {
    private String id;
    private String referenceCode;
    private String status;
    private String method;
    private BigDecimal totalAmount;
}
