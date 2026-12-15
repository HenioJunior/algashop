package com.henio.algashop.billing.infrastructure.creditcard.fastpay;

import com.henio.algashop.billing.domain.model.creditcard.CreditCardProviderService;
import com.henio.algashop.billing.domain.model.creditcard.LimitedCreditCard;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.util.Optional;
import java.util.UUID;

@Service
@ConditionalOnProperty(name = "algashop.integrations.payment.provider", havingValue = "FASTPAY")
@RequiredArgsConstructor
public class CreditCardProviderServiceFastPayImpl implements CreditCardProviderService {

    private final FastPayCreditCardAPIClient fastPayCreditCardAPIClient;

    @Override
    public LimitedCreditCard register(UUID customerId, String tokenizedCard) {
        FastPayCreditCardRequest request = FastPayCreditCardRequest.builder()
                .tokenizedCard(tokenizedCard)
                .customerCode(customerId.toString())
                .build();

        try {
            FastPayCreditCardResponse response =
                    fastPayCreditCardAPIClient.create(request);

            return toLimitedCreditCard(response);

        } catch (HttpClientErrorException e) {

            String responseBody = e.getResponseBodyAsString();
            HttpStatusCode statusCode = e.getStatusCode();

            throw e;
        }
    }

    @Override
    public Optional<LimitedCreditCard> findById(String gatewayCardCode) {
        try {
            FastPayCreditCardResponse response =
                    fastPayCreditCardAPIClient.findById(gatewayCardCode);

            return Optional.of(toLimitedCreditCard(response));

        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }

    @Override
    public void delete(String gatewayCode) {
        fastPayCreditCardAPIClient.delete(gatewayCode);
    }

    private static LimitedCreditCard toLimitedCreditCard(FastPayCreditCardResponse response) {
        return LimitedCreditCard.builder()
                .gatewayCode(response.getId())
                .lastNumbers(response.getLastNumbers())
                .brand(response.getBrand())
                .expMonth(response.getExpMonth())
                .expYear(response.getExpYear())
                .build();
    }
}
