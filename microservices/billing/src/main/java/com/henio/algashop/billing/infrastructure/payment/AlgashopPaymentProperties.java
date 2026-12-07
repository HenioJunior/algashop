package com.henio.algashop.billing.infrastructure.payment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@ConfigurationProperties("algashop.integrations.payment")
@Data
@Validated
public class AlgashopPaymentProperties {
    @NotNull
    private AlgaShopPaymentProvider provider;

    @NotNull
    @Valid
    private FastPayProperties fastPay;



    public enum AlgaShopPaymentProvider {
        FAKE,
        FASTPAY
    }

    @Validated
    @Data
    public static class FastPayProperties {
        @NotBlank
        private String hostname;

        @NotBlank
        @ToString.Exclude
        private String privateToken;

        @NotBlank
        private String webhookUrl;
    }
}
