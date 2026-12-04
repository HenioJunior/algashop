package com.henio.algashop.billing.domain.model.creditcard;

import java.util.Optional;
import java.util.UUID;

public interface CreditCardProviderService {
        LimitedCreditCard register(UUID customerId, String tokenizedCard);
        Optional<LimitedCreditCard> findById(String gatewayCardCode);
        void delete(String gatewayCode);
}
