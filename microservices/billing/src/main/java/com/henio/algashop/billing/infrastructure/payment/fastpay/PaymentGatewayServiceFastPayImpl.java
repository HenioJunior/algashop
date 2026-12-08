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
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@ConditionalOnProperty(name = "algashop.integrations.payment.provider", havingValue = "FASTPAY")
@RequiredArgsConstructor
public class PaymentGatewayServiceFastPayImpl implements PaymentGatewayService {

    private final FastPayPaymentAPIClient fastPayPaymentAPIClient;
    private final CreditCardRepository creditCardRepository;

    private final AlgashopPaymentProperties algaShopPaymentProperties;

    @Override
    public Payment capture(PaymentRequest paymentRequest) {

        FastPayPaymentRequest fastPayPaymentRequest = convertToFastPayPaymentRequest(paymentRequest);
        FastPayPaymentResponse response = fastPayPaymentAPIClient.capture(fastPayPaymentRequest);
        return convertToPayment(response);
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
        var builder = Payment.builder()
                .gatewayCode(response.getId())
                .invoiceId(UUID.fromString(response.getReferenceCode()));

        FastPayPaymentMethod fastPayPaymentMethod;

        try {
            fastPayPaymentMethod = FastPayPaymentMethod.valueOf(response.getMethod());
        } catch (Exception e) {
            throw new IllegalArgumentException("Unknown payment method: " + response.getMethod());
        }

        FastPayPaymentStatus fastPayPaymentStatus;

        try {
            fastPayPaymentStatus = FastPayPaymentStatus.valueOf(response.getStatus());
        } catch (Exception e) {
            throw new IllegalArgumentException("Unknown payment status: " + response.getStatus());
        }

        builder.method(FastPayEnumConverter.convert(fastPayPaymentMethod));
        builder.status(FastPayEnumConverter.convert(fastPayPaymentStatus));

        return builder.build();
    }
}
