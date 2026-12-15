package com.henio.algashop.billing.infrastructure.payment.fastpay.webhook;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/webhooks/fastpay")
@RequiredArgsConstructor
public class FastPayWebhookController {

    private final FastPayWebhookHandler fastPayWebhookHandler;

    @PostMapping
    public void receive(@Valid @RequestBody FastPayPaymentWebhookEvent event) {
        fastPayWebhookHandler.process(event);

    }

}
