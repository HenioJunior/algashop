package com.henio.algashop.billing.infrastructure.payment.fastpay;

import com.henio.algashop.billing.domain.model.creditcard.CreditCard;
import com.henio.algashop.billing.domain.model.creditcard.CreditCardRepository;
import com.henio.algashop.billing.domain.model.creditcard.LimitedCreditCard;
import com.henio.algashop.billing.domain.model.invoice.InvoiceTestDataBuilder;
import com.henio.algashop.billing.domain.model.invoice.PaymentMethod;
import com.henio.algashop.billing.domain.model.invoice.payment.Payment;
import com.henio.algashop.billing.domain.model.invoice.payment.PaymentRequest;
import com.henio.algashop.billing.infrastructure.AbstractFastPayIT;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.AssertionsForInterfaceTypes.assertThat;

@SpringBootTest
@Transactional
class PaymentGatewayServiceFastPayImplIT extends AbstractFastPayIT {

    @Autowired
    private PaymentGatewayServiceFastPayImpl paymentGatewayServiceFastPay;

    @Autowired
    private CreditCardRepository creditCardRepository;

    @BeforeAll
    public static void beforeAll() {
        startMock();
    }

    @AfterAll
    public static void afterAll() {
        stopMock();
    }


    @Test
    void shouldProcessPaymentWithCreditCard() {
        LimitedCreditCard limitedCreditCard = registerCreditCard();

        CreditCard creditCard = CreditCard.brandNew(
                validCustomerId,
                limitedCreditCard.getLastNumbers(),
                limitedCreditCard.getBrand(),
                limitedCreditCard.getExpMonth(),
                limitedCreditCard.getExpYear(),
                limitedCreditCard.getGatewayCode());

        creditCardRepository.save(creditCard);

        var invoiceId = UUID.randomUUID();

        PaymentRequest paymentRequest = PaymentRequest.builder()
                .paymentMethod(PaymentMethod.CREDIT_CARD)
                .amount(new BigDecimal("1000.00"))
                .invoiceId(invoiceId)
                .creditCardId(creditCard.getId())
                .payer(InvoiceTestDataBuilder.aPayer())
                .build();

        Payment payment = paymentGatewayServiceFastPay.capture(paymentRequest);

        assertThat(payment.getInvoiceId()).isEqualTo(invoiceId);
        System.out.println(payment.getGatewayCode());
    }
}