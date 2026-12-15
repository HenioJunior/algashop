package com.henio.algashop.billing.infrastructure.payment.fastpay.webhook;

import com.henio.algashop.billing.application.invoice.management.InvoiceManagementApplicationService;
import com.henio.algashop.billing.infrastructure.payment.fastpay.FastPayEnumConverter;
import com.henio.algashop.billing.infrastructure.payment.fastpay.FastPayPaymentStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class FastPayWebhookHandler {

    private final InvoiceManagementApplicationService invoiceManagementApplicationService;

    public void process(@Valid FastPayPaymentWebhookEvent event) {
        log.info("Processing webhook event: {}", event);
        invoiceManagementApplicationService.updatePaymentStatus(
                UUID.fromString(event.getReferenceCode()),
                FastPayEnumConverter.convert(FastPayPaymentStatus.valueOf(event.getStatus()))
        );
    }
}
