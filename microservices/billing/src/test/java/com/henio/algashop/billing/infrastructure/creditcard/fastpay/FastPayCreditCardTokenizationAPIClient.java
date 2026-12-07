package com.henio.algashop.billing.infrastructure.creditcard.fastpay;

import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.PostExchange;

public interface FastPayCreditCardTokenizationAPIClient {
    @PostExchange("/api/v1/public/tokenized-cards")
    FastPayTokenizedCreditCardModel tokenize(@RequestBody FastPayTokenizationRequest request);
}
