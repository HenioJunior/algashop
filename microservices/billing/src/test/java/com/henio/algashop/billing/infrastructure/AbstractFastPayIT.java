package com.henio.algashop.billing.infrastructure;

import com.henio.algashop.billing.domain.model.creditcard.LimitedCreditCard;
import com.henio.algashop.billing.infrastructure.creditcard.fastpay.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.time.Year;
import java.util.UUID;

@Import(FastPayCreditCardTokenizationAPIClientConfig.class)
public abstract class AbstractFastPayIT {

    @Autowired
    protected CreditCardProviderServiceFastPayImpl creditCardProvider;

    @Autowired
    protected FastPayCreditCardTokenizationAPIClient tokenizationAPIClient;

    protected static final UUID validCustomerId = UUID.randomUUID();
    protected static final String alwaysPaidCardNumber = "4622943127011022";

    protected LimitedCreditCard registerCreditCard() {
        FastPayTokenizationRequest request = FastPayTokenizationRequest.builder()
                .number(alwaysPaidCardNumber)
                .cvv("222")
                .expMonth(1)
                .holderName("John Doe")
                .holderDocument("12345")
                .expYear(Year.now().getValue() + 5)
                .build();

        FastPayTokenizedCreditCardModel response = tokenizationAPIClient.tokenize(request);
        return creditCardProvider.register(validCustomerId, response.getTokenizedCard());
    }
}
