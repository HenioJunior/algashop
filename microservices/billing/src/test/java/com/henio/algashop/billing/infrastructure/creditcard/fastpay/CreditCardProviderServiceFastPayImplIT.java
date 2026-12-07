package com.henio.algashop.billing.infrastructure.creditcard.fastpay;

import com.henio.algashop.billing.domain.model.creditcard.LimitedCreditCard;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Year;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class CreditCardProviderServiceFastPayImplIT {

    @Autowired
    private CreditCardProviderServiceFastPayImpl creditCardProvider;

    @Autowired
    private FastPayCreditCardTokenizationAPIClient tokenizationAPIClient;

    private static final UUID validCustomerId = UUID.randomUUID();

    private static final String alwaysPaidCardNumber = "4622943127011022";

    @Test
    void shouldRegisterCreditCard() {
        LimitedCreditCard limitedCreditCard = registerCreditCard();

        assertThat(limitedCreditCard.getGatewayCode()).isNotBlank();
    }

    @Test
    void shouldFindRegisteredCreditCard() {
        LimitedCreditCard limitedCreditCard = registerCreditCard();

        LimitedCreditCard limitedCreditCardFound = creditCardProvider.findById(limitedCreditCard.getGatewayCode()).orElseThrow();

        assertThat(limitedCreditCard.getGatewayCode()).isEqualTo(limitedCreditCardFound.getGatewayCode());
    }

    @Test
    void shouldDeleteRegisteredCreditCard() {
        LimitedCreditCard limitedCreditCard = registerCreditCard();

        creditCardProvider.delete(limitedCreditCard.getGatewayCode());

        assertThat(creditCardProvider.findById(limitedCreditCard.getGatewayCode())).isEmpty();
    }

    private LimitedCreditCard registerCreditCard() {
        FastPayTokenizationRequest request = FastPayTokenizationRequest.builder()
                .number(alwaysPaidCardNumber)
                .cvv("222")
                .holderName("John Doe")
                .holderDocument("123456789")
                .expMonth(12)
                .expYear(Year.now().plusYears(5).getValue())
                .build();

        FastPayTokenizedCreditCardModel response = tokenizationAPIClient.tokenize(request);

        return creditCardProvider.register(validCustomerId, response.getTokenizedCard());
    }

}