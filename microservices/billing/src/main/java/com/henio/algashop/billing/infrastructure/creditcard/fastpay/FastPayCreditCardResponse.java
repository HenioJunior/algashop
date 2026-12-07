package com.henio.algashop.billing.infrastructure.creditcard.fastpay;

import lombok.Data;

@Data
public class FastPayCreditCardResponse {
    private String id;
    private String lastNumbers;
    private Integer expMonth;
    private Integer expYear;
    private String brand;
}
