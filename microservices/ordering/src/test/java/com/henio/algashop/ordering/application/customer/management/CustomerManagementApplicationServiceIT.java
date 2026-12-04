package com.henio.algashop.ordering.application.customer.management;

import com.henio.algashop.ordering.application.customer.notification.CustomerNotificationApplicationService;
import com.henio.algashop.ordering.application.customer.notification.NotifyNewRegistrationInput;
import com.henio.algashop.ordering.application.customer.query.CustomerOutput;
import com.henio.algashop.ordering.application.customer.query.CustomerQueryService;
import com.henio.algashop.ordering.domain.model.customer.CustomerId;
import com.henio.algashop.ordering.domain.model.customer.event.CustomerRegisteredEvent;
import com.henio.algashop.ordering.domain.model.customer.exception.CustomerAlreadyArchivedException;
import com.henio.algashop.ordering.domain.model.customer.exception.CustomerEmailIsInUseException;
import com.henio.algashop.ordering.domain.model.customer.exception.CustomerNotFoundException;
import com.henio.algashop.ordering.domain.model.shared.DomainException;
import com.henio.algashop.ordering.infrastructure.listener.customer.CustomerEventListener;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Sql(
        scripts = "classpath:db/testData/afterMigrate.sql",
        executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD,
        config = @SqlConfig(
                transactionMode = SqlConfig.TransactionMode.ISOLATED
        )
)
class CustomerManagementApplicationServiceIT {

    @MockitoSpyBean
    private CustomerEventListener customerEventListener;

    @MockitoSpyBean
    private CustomerNotificationApplicationService customerNotificationApplicationService;

    @Autowired
    private CustomerManagementApplicationService customerManagementApplicationService;

    @Autowired
    private CustomerQueryService customerQueryService;

    @Test
    void shouldGenerateNewCustomer() {
        CustomerInput input = CustomerInputTestDataBuilder.aCustomer().build();

        CustomerId customerId = customerManagementApplicationService.create(input);
        assertThat(customerId).isNotNull();

        CustomerOutput customerOutput = customerQueryService.findById(customerId.value());

        assertThat(customerOutput).extracting(
                CustomerOutput::getId,
                CustomerOutput::getFirstName,
                CustomerOutput::getLastName,
                CustomerOutput::getEmail,
                CustomerOutput::getBirthDate
        ).contains(
                customerId.value(),
                "John",
                "Doe",
                "johndoe2@email.com",
                LocalDate.of(1991, 7,5)
        );

        assertThat(customerOutput.getRegisteredAt()).isNotNull();

        Mockito.verify(customerEventListener)
                .listen(Mockito.any(CustomerRegisteredEvent.class));

        Mockito.verify(customerNotificationApplicationService)
                .notifyNewRegistration(Mockito.any(NotifyNewRegistrationInput.class));
    }

    @Test
    void shouldUpdateCustomer() {
        CustomerInput customerInput = CustomerInputTestDataBuilder.aCustomer().email("johndoe2@email.com").build();
        CustomerUpdateInput customerUpdate = CustomerUpdateInputTestDataBuilder.aCustomerUpdate().build();

        CustomerId customerId = customerManagementApplicationService.create(customerInput);
        assertThat(customerId).isNotNull();

        customerManagementApplicationService.update(customerId.value(), customerUpdate);

        CustomerOutput customerOutput = customerQueryService.findById(customerId.value());

        assertThat(customerOutput)
                .extracting(
                        CustomerOutput::getId,
                        CustomerOutput::getFirstName,
                        CustomerOutput::getLastName,
                        CustomerOutput::getEmail,
                        CustomerOutput::getBirthDate
                ).containsExactly(
                        customerId.value(),
                        "Matt",
                        "Damon",
                        "matt.damon@email.com",
                        LocalDate.of(1991, 7,5)
                );

        assertThat(customerOutput.getRegisteredAt()).isNotNull();
    }

    @Test
    void shouldArchiveCustomer() {
        CustomerInput customerInput = CustomerInputTestDataBuilder.aCustomer().build();

        CustomerId customerId = customerManagementApplicationService.create(customerInput);

        customerManagementApplicationService.archive(customerId.value());

        CustomerOutput customerOutput =
                customerQueryService.findById(customerId.value());

        assertThat(customerOutput).isNotNull();
        assertThat(customerOutput.getArchived()).isTrue();
        assertThat(customerOutput.getArchivedAt()).isNotNull();

        assertThat(customerOutput.getFirstName()).isEqualTo("Anonymous");
        assertThat(customerOutput.getLastName()).isEqualTo("Customer");

        assertThat(customerOutput.getBirthDate()).isNull();
        assertThat(customerOutput.getPhone()).isNull();
        assertThat(customerOutput.getDocument()).isNull();

        assertThat(customerOutput.getEmail())
                .endsWith("@anonymous.invalid");

        assertThat(customerOutput.getPromotionNotificationsAllowed())
                .isFalse();
    }

    @Test
    void shouldThrowExceptionWhenArchivingNonExistingCustomer() {
        assertThatThrownBy(() -> customerManagementApplicationService.archive(UUID.randomUUID()))
                .isInstanceOf(CustomerNotFoundException.class);
    }

    @Test
    void shouldThrowExceptionWhenArchivingAlreadyArchivedCustomer() {
        CustomerInput customerInput = CustomerInputTestDataBuilder.aCustomer().build();

        CustomerId customerId = customerManagementApplicationService.create(customerInput);

        customerManagementApplicationService.archive(customerId.value());

        CustomerOutput customerOutput =
                customerQueryService.findById(customerId.value());

        assertThat(customerOutput.getArchived()).isTrue();

        assertThatThrownBy(() -> customerManagementApplicationService.archive(customerId.value()))
                .isInstanceOf(CustomerAlreadyArchivedException.class);
    }

    @Test
    void shouldSuccessfullyChangeEmail() {
        CustomerInput customerInput = CustomerInputTestDataBuilder.aCustomer().build();

        CustomerId customerId = customerManagementApplicationService.create(customerInput);

        customerManagementApplicationService.changeEmail(customerId.value(), "new@email.com");

        CustomerOutput customerOutput =
                customerQueryService.findById(customerId.value());

        assertThat(customerOutput.getEmail()).isEqualTo("new@email.com");
    }

    @Test
    void shouldThrowExceptionWhenChangingEmailOfNonExistingCustomer() {
        assertThatThrownBy(() -> customerManagementApplicationService.changeEmail(UUID.randomUUID(), "new@email.com"))
                .isInstanceOf(CustomerNotFoundException.class);
    }

    @Test
    void shouldThrowExceptionWhenChangingEmailOfArchivedCustomer() {
        CustomerInput customerInput = CustomerInputTestDataBuilder.aCustomer().build();

        CustomerId customerId = customerManagementApplicationService.create(customerInput);

        customerManagementApplicationService.archive(customerId.value());

        assertThatThrownBy(() -> customerManagementApplicationService.changeEmail(customerId.value(), "new@email.com"))
                .isInstanceOf(CustomerAlreadyArchivedException.class);
    }

    @Test
    void shouldThrowExceptionWhenChangingEmailWithInvalidFormat() {
        CustomerInput customerInput = CustomerInputTestDataBuilder.aCustomer().build();

        CustomerId customerId = customerManagementApplicationService.create(customerInput);

        assertThatThrownBy(() -> customerManagementApplicationService
                .changeEmail(customerId.value(), "email.com"))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void shouldThrowExceptionWhenEmailIsInUse() {
        CustomerInput customerInput = CustomerInputTestDataBuilder.aCustomer().build();

        CustomerId customerId = customerManagementApplicationService.create(customerInput);

        assertThatThrownBy(() -> customerManagementApplicationService
                .changeEmail(customerId.value(), "johndoe@email.com"))
                .isInstanceOf(CustomerEmailIsInUseException.class);
    }
}