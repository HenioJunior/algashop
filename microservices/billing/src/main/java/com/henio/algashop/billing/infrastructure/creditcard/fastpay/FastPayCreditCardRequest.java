package com.henio.algashop.billing.infrastructure.creditcard.fastpay;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class FastPayCreditCardRequest {
    private String tokenizedCard;
    private String customerCode;
}
