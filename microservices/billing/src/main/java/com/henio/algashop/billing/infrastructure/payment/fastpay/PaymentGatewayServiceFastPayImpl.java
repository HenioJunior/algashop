package com.henio.algashop.billing.infrastructure.payment.fastpay;

import com.henio.algashop.billing.domain.model.creditcard.CreditCard;
import com.henio.algashop.billing.domain.model.creditcard.CreditCardNotFoundException;
import com.henio.algashop.billing.domain.model.creditcard.CreditCardRepository;
import com.henio.algashop.billing.domain.model.invoice.Address;
import com.henio.algashop.billing.domain.model.invoice.Payer;
import com.henio.algashop.billing.domain.model.invoice.payment.Payment;
import com.henio.algashop.billing.domain.model.invoice.payment.PaymentGatewayService;
import com.henio.algashop.billing.domain.model.invoice.payment.PaymentRequest;
import com.henio.algashop.billing.infrastructure.payment.AlgashopPaymentProperties;
import com.henio.algashop.billing.shared.BadGatewayException;
import com.henio.algashop.billing.shared.GatewayTimeoutException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;

import java.util.UUID;

@Slf4j
@Service
@ConditionalOnProperty(
        name = "algashop.integrations.payment.provider",
        havingValue = "FASTPAY"
)
@RequiredArgsConstructor
public class PaymentGatewayServiceFastPayImpl implements PaymentGatewayService {

    private final FastPayPaymentAPIClient fastPayPaymentAPIClient;
    private final CreditCardRepository creditCardRepository;

    private final AlgashopPaymentProperties algaShopPaymentProperties;

    @Override
    public Payment capture(PaymentRequest paymentRequest) {

        FastPayPaymentRequest fastPayPaymentRequest =
                convertToFastPayPaymentRequest(paymentRequest);

        try {
            FastPayPaymentResponse response =
                    fastPayPaymentAPIClient.capture(fastPayPaymentRequest);

            log.info("FastPay payment capture completed for invoice {}",
                    paymentRequest.getInvoiceId());

            return convertToPayment(response);

        } catch (ResourceAccessException e) {
            throw new GatewayTimeoutException(
                    "Payment gateway is unavailable or timed out", e);

        } catch (RestClientException e) {
            throw new BadGatewayException(
                    "An unexpected error occurred in the payment gateway", e);
        }
    }

    @Override
    public Payment findByCode(String gatewayCode) {
        return null;
    }

    private FastPayPaymentRequest convertToFastPayPaymentRequest(PaymentRequest paymentRequest) {
        Payer payer = paymentRequest.getPayer();
        Address address = payer.getAddress();

        var builder = FastPayPaymentRequest.builder()
                .totalAmount(paymentRequest.getAmount())
                .referenceCode(paymentRequest.getInvoiceId().toString())
                .fullName(payer.getFullName())
                .document(payer.getDocument())
                .phone(payer.getPhone())
                .zipCode(address.getZipCode())
                .addressLine1(address.getStreet() + ", " + address.getNumber())
                .addressLine2(address.getComplement())
                .replyToUrl(algaShopPaymentProperties.getFastPay().getWebhookUrl());

        switch (paymentRequest.getPaymentMethod()) {
            case CREDIT_CARD -> {
                builder.method(FastPayPaymentMethod.CREDIT.name());
                CreditCard creditCard = creditCardRepository.findById(paymentRequest.getCreditCardId())
                        .orElseThrow(() -> new CreditCardNotFoundException("CreditCard not found!"));
                builder.creditCardId(creditCard.getGatewayCode());
            }
            case GATEWAY_BALANCE -> builder.method(FastPayPaymentMethod.GATEWAY_BALANCE.name());
        }

        return builder.build();
    }

    private Payment convertToPayment(FastPayPaymentResponse response) {

        if (response == null) {
            throw new BadGatewayException(
                    "Payment gateway returned an empty response");
        }

        try {
            FastPayPaymentMethod method =
                    FastPayPaymentMethod.valueOf(response.getMethod());

            FastPayPaymentStatus status =
                    FastPayPaymentStatus.valueOf(response.getStatus());

            return Payment.builder()
                    .gatewayCode(response.getId())
                    .invoiceId(UUID.fromString(response.getReferenceCode()))
                    .method(FastPayEnumConverter.convert(method))
                    .status(FastPayEnumConverter.convert(status))
                    .build();

        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BadGatewayException(
                    "Payment gateway returned an invalid response", e);
        }
    }
}
