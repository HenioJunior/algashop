package com.henio.algashop.ordering.infrastructure.listener.customer;

import com.henio.algashop.ordering.application.customer.loyaltypoints.CustomerLoyaltyPointsApplicationService;
import com.henio.algashop.ordering.application.customer.notification.CustomerNotificationApplicationService;
import com.henio.algashop.ordering.application.customer.notification.NotifyNewRegistrationInput;
import com.henio.algashop.ordering.domain.model.commons.Email;
import com.henio.algashop.ordering.domain.model.commons.FullName;
import com.henio.algashop.ordering.domain.model.customer.CustomerId;
import com.henio.algashop.ordering.domain.model.customer.event.CustomerRegisteredEvent;
import com.henio.algashop.ordering.domain.model.order.OrderId;
import com.henio.algashop.ordering.domain.model.order.event.OrderReadyEvent;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.time.OffsetDateTime;

@SpringJUnitConfig(CustomerEventListener.class)
class CustomerEventListenerIT {

    @Autowired
    private ApplicationEventPublisher applicationEventPublisher;

    @MockitoBean
    private CustomerNotificationApplicationService notificationApplicationService;

    @MockitoBean
    private CustomerLoyaltyPointsApplicationService loyaltyPointsApplicationService;

    @Test
    void shouldListenOrderReadyEvent() {
        OrderId orderId = new OrderId();
        CustomerId customerId = new CustomerId();

        OrderReadyEvent event = new OrderReadyEvent(
                orderId,
                customerId,
                OffsetDateTime.now()
        );

        applicationEventPublisher.publishEvent(event);

        Mockito.verify(loyaltyPointsApplicationService)
                .addLoyaltyPoints(
                        customerId.value(),
                        orderId.value().toString()
                );
    }

    @Test
    void shouldListenCustomerRegisteredEvent() {
        CustomerRegisteredEvent event = new CustomerRegisteredEvent(
                new CustomerId(),
                OffsetDateTime.now(),
                new FullName("John", "Doe"),
                new Email("test@test.com")
        );

        applicationEventPublisher.publishEvent(event);

        Mockito.verify(notificationApplicationService)
                .notifyNewRegistration(
                        Mockito.any(NotifyNewRegistrationInput.class)
                );
    }
}