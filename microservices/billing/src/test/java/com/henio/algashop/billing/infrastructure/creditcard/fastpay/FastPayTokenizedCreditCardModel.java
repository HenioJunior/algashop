package com.henio.algashop.billing.infrastructure.creditcard.fastpay;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class FastPayTokenizedCreditCardModel {
    private String tokenizedCard;
    private OffsetDateTime expiresAt;
}
