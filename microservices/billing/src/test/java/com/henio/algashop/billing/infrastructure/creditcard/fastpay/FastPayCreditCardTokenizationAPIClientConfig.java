package com.henio.algashop.billing.infrastructure.creditcard.fastpay;

import com.henio.algashop.billing.infrastructure.payment.AlgashopPaymentProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

@Configuration
public class FastPayCreditCardTokenizationAPIClientConfig {

    @Bean
    public FastPayCreditCardTokenizationAPIClient fastpayCreditCardTokenizationAPIClient(
            RestClient.Builder builder,
            AlgashopPaymentProperties properties,
            @Value("${algashop.integrations.payment.fastpay.public-token}") String publicToken
    ) {
        var fastPayProperties = properties.getFastPay();

        RestClient restClient = builder
                .baseUrl(fastPayProperties.getHostname())
                .requestInterceptor((request, body, execution) -> {
                    request.getHeaders().set(
                            "Token",
                            publicToken
                    );

                    return execution.execute(request, body);

                }).build();

        RestClientAdapter adapter = RestClientAdapter.create(restClient);

        HttpServiceProxyFactory proxyFactory = HttpServiceProxyFactory.builderFor(adapter).build();

        return proxyFactory.createClient(FastPayCreditCardTokenizationAPIClient.class);
    }

}
