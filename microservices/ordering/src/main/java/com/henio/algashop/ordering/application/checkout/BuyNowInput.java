package com.henio.algashop.ordering.application.checkout;

import com.henio.algashop.ordering.application.order.query.BillingData;
import com.henio.algashop.ordering.domain.model.order.CreditCardId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class BuyNowInput {

    @Valid
    @NotNull
    private ShippingInput shipping;

    @Valid
    @NotNull
    private BillingData billing;

    @NotNull
    private UUID productId;

    @NotNull
    private UUID customerId;

    @Positive
    @NotNull
    private Integer quantity;

    @NotBlank
    private String paymentMethod;

    private UUID creditCardId;
}
