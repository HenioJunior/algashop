
package com.henio.algashop.ordering.application.customer.management;

import com.henio.algashop.ordering.application.customer.query.CustomerOutput;
import com.henio.algashop.ordering.application.customer.query.CustomerQueryService;
import com.henio.algashop.ordering.domain.model.customer.CustomerId;
import com.henio.algashop.ordering.domain.model.customer.event.CustomerRegisteredEvent;
import com.henio.algashop.ordering.domain.model.customer.exception.CustomerAlreadyArchivedException;
import com.henio.algashop.ordering.domain.model.customer.exception.CustomerEmailIsInUseException;
import com.henio.algashop.ordering.domain.model.customer.exception.CustomerNotFoundException;
import com.henio.algashop.ordering.domain.model.shared.DomainException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
@RecordApplicationEvents
class CustomerManagementApplicationServiceIT {

    private static final String NEW_EMAIL = "new@email.com";

    @Autowired
    private CustomerManagementApplicationService service;

    @Autowired
    private CustomerQueryService customerQueryService;

    @Autowired
    private ApplicationEvents applicationEvents;

    @Test
    void shouldGenerateNewCustomer() {
        CustomerInput input = CustomerInputTestDataBuilder
                .aCustomer()
                .build();

        CustomerId customerId = service.create(input);

        assertThat(customerId).isNotNull();

        CustomerOutput customer = findCustomer(customerId);

        assertThat(customer)
                .extracting(
                        CustomerOutput::getId,
                        CustomerOutput::getFirstName,
                        CustomerOutput::getLastName,
                        CustomerOutput::getEmail,
                        CustomerOutput::getBirthDate
                )
                .containsExactly(
                        customerId.value(),
                        "John",
                        "Doe",
                        "johndoe2@email.com",
                        LocalDate.of(1991, 7, 5)
                );

        assertThat(customer.getRegisteredAt()).isNotNull();

        assertThat(applicationEvents.stream(CustomerRegisteredEvent.class))
                .hasSize(1);
    }

    @Test
    void shouldUpdateCustomer() {
        CustomerId customerId = createCustomer();

        CustomerUpdateInput customerUpdate =
                CustomerUpdateInputTestDataBuilder
                        .aCustomerUpdate()
                        .build();

        service.update(customerId.value(), customerUpdate);

        CustomerOutput customer = findCustomer(customerId);

        assertThat(customer)
                .extracting(
                        CustomerOutput::getId,
                        CustomerOutput::getFirstName,
                        CustomerOutput::getLastName,
                        CustomerOutput::getEmail,
                        CustomerOutput::getBirthDate
                )
                .containsExactly(
                        customerId.value(),
                        "Matt",
                        "Damon",
                        "matt.damon@email.com",
                        LocalDate.of(1991, 7, 5)
                );

        assertThat(customer.getRegisteredAt()).isNotNull();
    }

    @Test
    void shouldArchiveCustomer() {
        CustomerId customerId = createCustomer();

        service.archive(customerId.value());

        CustomerOutput customer = findCustomer(customerId);

        assertThat(customer.getArchived()).isTrue();
        assertThat(customer.getArchivedAt()).isNotNull();

        assertThat(customer.getFirstName())
                .isEqualTo("Anonymous");

        assertThat(customer.getLastName())
                .isEqualTo("Customer");

        assertThat(customer.getBirthDate()).isNull();
        assertThat(customer.getPhone()).isNull();
        assertThat(customer.getDocument()).isNull();

        assertThat(customer.getEmail())
                .endsWith("@anonymous.invalid");

        assertThat(customer.getPromotionNotificationsAllowed())
                .isFalse();
    }

    @Test
    void shouldThrowExceptionWhenArchivingNonExistingCustomer() {
        UUID nonExistingCustomerId = UUID.randomUUID();

        assertThatThrownBy(() ->
                service.archive(nonExistingCustomerId))
                .isInstanceOf(CustomerNotFoundException.class);
    }

    @Test
    void shouldThrowExceptionWhenArchivingAlreadyArchivedCustomer() {
        CustomerId customerId = createArchivedCustomer();

        assertThat(findCustomer(customerId).getArchived())
                .isTrue();

        assertThatThrownBy(() ->
                service.archive(customerId.value()))
                .isInstanceOf(CustomerAlreadyArchivedException.class);
    }

    @Test
    void shouldSuccessfullyChangeEmail() {
        CustomerId customerId = createCustomer();

        service.changeEmail(customerId.value(), NEW_EMAIL);

        assertThat(findCustomer(customerId).getEmail())
                .isEqualTo(NEW_EMAIL);
    }

    @Test
    void shouldThrowExceptionWhenChangingEmailOfNonExistingCustomer() {
        UUID nonExistingCustomerId = UUID.randomUUID();

        assertThatThrownBy(() ->
                service.changeEmail(nonExistingCustomerId, NEW_EMAIL))
                .isInstanceOf(CustomerNotFoundException.class);
    }

    @Test
    void shouldThrowExceptionWhenChangingEmailOfArchivedCustomer() {
        CustomerId customerId = createArchivedCustomer();

        assertThatThrownBy(() ->
                service.changeEmail(customerId.value(), NEW_EMAIL))
                .isInstanceOf(CustomerAlreadyArchivedException.class);
    }

    @Test
    void shouldThrowExceptionWhenChangingEmailWithInvalidFormat() {
        CustomerId customerId = createCustomer();

        assertThatThrownBy(() ->
                service.changeEmail(customerId.value(), "email.com"))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void shouldThrowExceptionWhenEmailIsInUse() {
        CustomerId customerId = createCustomer();

        assertThatThrownBy(() ->
                service.changeEmail(
                        customerId.value(),
                        "johndoe@email.com"
                ))
                .isInstanceOf(CustomerEmailIsInUseException.class);
    }

    private CustomerId createCustomer() {
        CustomerInput input = CustomerInputTestDataBuilder
                .aCustomer()
                .email("johndoe2@email.com")
                .build();

        CustomerId customerId = service.create(input);

        assertThat(customerId).isNotNull();

        return customerId;
    }

    private CustomerId createArchivedCustomer() {
        CustomerId customerId = createCustomer();

        service.archive(customerId.value());

        return customerId;
    }

    private CustomerOutput findCustomer(CustomerId customerId) {
        return customerQueryService.findById(customerId.value());
    }
}
