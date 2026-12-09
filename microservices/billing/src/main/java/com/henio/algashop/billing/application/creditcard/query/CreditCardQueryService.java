package com.henio.algashop.billing.application.creditcard.query;

import java.util.List;
import java.util.UUID;

public interface CreditCardQueryService {
    CreditCardOutput findOne(UUID customerId, UUID creditCardId);
    List<CreditCardOutput> findAllByCustomerId(UUID customerId);
}
