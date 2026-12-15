package com.henio.algashop.billing.infrastructure.creditcard.fastpay;

import com.henio.algashop.billing.domain.model.creditcard.LimitedCreditCard;
import com.henio.algashop.billing.infrastructure.AbstractFastPayIT;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class CreditCardProviderServiceFastPayImplIT extends AbstractFastPayIT {

    @Autowired
    private CreditCardProviderServiceFastPayImpl creditCardProvider;

    @BeforeAll
    public static void beforeAll() {
        startMock();
    }

    @AfterAll
    public static void afterAll() {
        stopMock();
    }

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

    }
}