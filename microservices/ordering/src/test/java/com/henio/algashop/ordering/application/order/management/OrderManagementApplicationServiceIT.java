
package com.henio.algashop.ordering.application.order.management;

import com.henio.algashop.ordering.application.customer.query.CustomerQueryService;
import com.henio.algashop.ordering.domain.model.customer.CustomerTestDataBuilder;
import com.henio.algashop.ordering.domain.model.customer.Customers;
import com.henio.algashop.ordering.domain.model.order.*;
import com.henio.algashop.ordering.domain.model.order.event.OrderCanceledEvent;
import com.henio.algashop.ordering.domain.model.order.event.OrderPaidEvent;
import com.henio.algashop.ordering.domain.model.order.event.OrderReadyEvent;
import com.henio.algashop.ordering.domain.model.order.exception.OrderNotFoundException;
import com.henio.algashop.ordering.domain.model.order.exception.OrderStatusCannotBeChangedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

@SpringBootTest
@Transactional
@RecordApplicationEvents
class OrderManagementApplicationServiceIT {

    @Autowired
    private OrderManagementApplicationService service;

    @Autowired
    private Orders orders;

    @Autowired
    private Customers customers;

    @Autowired
    private CustomerQueryService customerQueryService;

    @Autowired
    private ApplicationEvents applicationEvents;

    @BeforeEach
    void setup() {
        if (!customers.exists(CustomerTestDataBuilder.DEFAULT_CUSTOMER_ID)) {
            customers.add(
                    CustomerTestDataBuilder.existingCustomer().build()
            );
        }
    }

    @Test
    void shouldCancelOrderSuccessfully() {
        Order order = createOrder(OrderStatus.PLACED);

        applicationEvents.clear();

        service.cancel(order.id().toString());

        assertThat(orders.ofId(order.id()))
                .hasValueSatisfying(updated -> {
                    assertThat(updated.status())
                            .isEqualTo(OrderStatus.CANCELED);

                    assertThat(updated.canceledAt())
                            .isNotNull();
                });

        assertThat(applicationEvents.stream(OrderCanceledEvent.class))
                .hasSize(1);
    }

    @Test
    void shouldThrowOrderNotFoundExceptionWhenCancellingNonExistingOrder() {
        String nonExistingOrderId = new OrderId().toString();

        assertThatExceptionOfType(OrderNotFoundException.class)
                .isThrownBy(() -> service.cancel(nonExistingOrderId));
    }

    @Test
    void shouldThrowOrderStatusCannotBeChangedExceptionWhenCancellingAlreadyCanceledOrder() {
        Order order = createOrder(OrderStatus.CANCELED);

        assertThatExceptionOfType(OrderStatusCannotBeChangedException.class)
                .isThrownBy(() -> service.cancel(order.id().toString()));
    }

    @Test
    void shouldMarkOrderAsPaidSuccessfully() {
        Order order = createOrder(OrderStatus.PLACED);

        applicationEvents.clear();

        service.markAsPaid(order.id().toString());

        assertThat(orders.ofId(order.id()))
                .hasValueSatisfying(updated -> {
                    assertThat(updated.status())
                            .isEqualTo(OrderStatus.PAID);

                    assertThat(updated.paidAt())
                            .isNotNull();
                });

        assertThat(applicationEvents.stream(OrderPaidEvent.class))
                .hasSize(1);
    }

    @Test
    void shouldThrowOrderNotFoundExceptionWhenMarkingNonExistingOrderAsPaid() {
        String nonExistingOrderId = new OrderId().toString();

        assertThatExceptionOfType(OrderNotFoundException.class)
                .isThrownBy(() -> service.markAsPaid(nonExistingOrderId));
    }

    @ParameterizedTest
    @EnumSource(
            value = OrderStatus.class,
            names = {"PAID", "CANCELED"}
    )
    void shouldThrowOrderStatusCannotBeChangedExceptionWhenMarkingOrderAsPaid(
            OrderStatus status) {

        Order order = createOrder(status);

        assertThatExceptionOfType(OrderStatusCannotBeChangedException.class)
                .isThrownBy(() -> service.markAsPaid(order.id().toString()));
    }

    @Test
    void shouldMarkOrderAsReadySuccessfully() {
        Order order = createOrder(OrderStatus.PAID);

        var customerId = order.customerId().value();

        var previousLoyaltyPoints = customerQueryService
                .findById(customerId)
                .getLoyaltyPoints();

        applicationEvents.clear();

        service.markAsReady(order.id().toString());

        assertThat(orders.ofId(order.id()))
                .hasValueSatisfying(updated -> {
                    assertThat(updated.status())
                            .isEqualTo(OrderStatus.READY);

                    assertThat(updated.readyAt())
                            .isNotNull();
                });

        assertThat(applicationEvents.stream(OrderReadyEvent.class))
                .hasSize(1);

        var updatedLoyaltyPoints = customerQueryService
                .findById(customerId)
                .getLoyaltyPoints();

        assertThat(updatedLoyaltyPoints)
                .isGreaterThan(previousLoyaltyPoints);
    }

    @Test
    void shouldThrowOrderNotFoundExceptionWhenMarkingNonExistingOrderAsReady() {
        String nonExistingOrderId = new OrderId().toString();

        assertThatExceptionOfType(OrderNotFoundException.class)
                .isThrownBy(() -> service.markAsReady(nonExistingOrderId));
    }

    @ParameterizedTest
    @EnumSource(
            value = OrderStatus.class,
            names = {"READY", "PLACED"}
    )
    void shouldThrowOrderStatusCannotBeChangedExceptionWhenMarkingOrderAsReady(
            OrderStatus status) {

        Order order = createOrder(status);

        assertThatExceptionOfType(OrderStatusCannotBeChangedException.class)
                .isThrownBy(() -> service.markAsReady(order.id().toString()));
    }

    private Order createOrder(OrderStatus status) {
        Order order = OrderTestDataBuilder.anOrder()
                .status(status)
                .build();

        orders.add(order);

        return order;
    }
}
