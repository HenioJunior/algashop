package com.henio.algashop.billingscheduler.infrastructure;

import com.henio.algashop.billingscheduler.application.CancelExpiredInvoicesApplicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@RequiredArgsConstructor
@Component
@Slf4j
public class CancelExpiredInvoicesScheduler {

    private final CancelExpiredInvoicesApplicationService applicationService;

    @Scheduled(fixedRate = 5000) // a cada 5 segundos
    void runTask() {
        log.info("Task started - Canceling expired invoices");

        applicationService.cancelExpiredInvoices();

        log.info("Task finished - Expired invoices");
    }
}
