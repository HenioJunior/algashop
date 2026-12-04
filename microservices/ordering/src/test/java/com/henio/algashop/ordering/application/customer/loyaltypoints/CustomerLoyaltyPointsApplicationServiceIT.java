package com.henio.algashop.ordering.application.customer.loyaltypoints;

import com.henio.algashop.ordering.domain.model.commons.Email;
import com.henio.algashop.ordering.domain.model.commons.Money;
import com.henio.algashop.ordering.domain.model.commons.Quantity;
import com.henio.algashop.ordering.domain.model.customer.*;
import com.henio.algashop.ordering.domain.model.customer.exception.CantAddLoyaltyPointsOrderIsNotReady;
import com.henio.algashop.ordering.domain.model.customer.exception.CustomerArchivedException;
import com.henio.algashop.ordering.domain.model.customer.exception.CustomerNotFoundException;
import com.henio.algashop.ordering.domain.model.order.Order;
import com.henio.algashop.ordering.domain.model.order.OrderStatus;
import com.henio.algashop.ordering.domain.model.order.OrderTestDataBuilder;
import com.henio.algashop.ordering.domain.model.order.Orders;
import com.henio.algashop.ordering.domain.model.order.exception.OrderNotBelongsToCustomerException;
import com.henio.algashop.ordering.domain.model.order.exception.OrderNotFoundException;
import com.henio.algashop.ordering.domain.model.product.Product;
import com.henio.algashop.ordering.domain.model.product.ProductTestDataBuilder;
import io.hypersistence.tsid.TSID;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@SpringBootTest
@Transactional
public class CustomerLoyaltyPointsApplicationServiceIT {

    @Autowired
    private CustomerLoyaltyPointsApplicationService loyaltyPointsService;

    @Autowired
    private Customers customers;

    @Autowired
    private Orders orders;

    private Customer customer;

    @BeforeEach
    public void setup() {
        customer = CustomerTestDataBuilder.brandNewCustomer().build();
        customers.add(customer);
    }

    @Test
    void shouldAddLoyaltyPointsToCustomerWhenOrderIsValidAndReady() {
        Customer customer = CustomerTestDataBuilder.brandNewCustomer().build();
        customers.add(customer);

        Order order = OrderTestDataBuilder.anOrder()
                .customerId(customer.id())
                .status(OrderStatus.DRAFT)
                .withItems(false)
                .build();

        Product product = ProductTestDataBuilder.aProduct().price(new Money("2500")).build();

        order.addItem(product, new Quantity(1));
        order.place();
        order.markAsPaid();
        order.markAsReady();

        orders.add(order);

        Customer updatedCustomer = customers.ofId(customer.id()).orElseThrow();
        Assertions.assertThat(updatedCustomer).isNotNull();
        Assertions.assertThat(updatedCustomer.loyaltyPoints()).isEqualTo(new LoyaltyPoints(10));
    }

    @Test
    void shouldThrowCustomerNotFoundExceptionWhenCustomerIdDoesNotExist() {
        UUID nonExistingCustomerId = UUID.randomUUID();

        Customer dummyCustomer = CustomerTestDataBuilder.brandNewCustomer()
                .email(new Email("dummy@example.com")).build();
        customers.add(dummyCustomer);

        Order order = OrderTestDataBuilder.anOrder()
                .customerId(dummyCustomer.id())
                .status(OrderStatus.READY)
                .build();
        orders.add(order);

        Assertions.assertThatExceptionOfType(CustomerNotFoundException.class)
                .isThrownBy(() -> loyaltyPointsService.addLoyaltyPoints(nonExistingCustomerId, order.id().toString()));
    }

    @Test
    void shouldThrowOrderNotFoundExceptionWhenOrderIdDoesNotExist() {
        Customer customer = CustomerTestDataBuilder.brandNewCustomer().build();
        customers.add(customer);
        String nonExistingOrderId = TSID.fast().toString();
        Assertions.assertThatExceptionOfType(OrderNotFoundException.class)
                .isThrownBy(() -> loyaltyPointsService.addLoyaltyPoints(customer.id().value(), nonExistingOrderId));
    }

    @Test
    void shouldThrowCustomerArchivedExceptionWhenCustomerIsArchived() {

        customer.archive();
        customers.add(customer);

        Order order = OrderTestDataBuilder.anOrder()
                .customerId(customer.id())
                .status(OrderStatus.READY)
                .build();

        Assertions.assertThatExceptionOfType(CustomerArchivedException.class)
                .isThrownBy(() -> orders.add(order)
                );
    }

    @Test
    void shouldThrowOrderNotBelongsToCustomerExceptionWhenOrderCustomerIdDoesNotMatch() {
        Customer customerA = CustomerTestDataBuilder.existingCustomer()
                .id(new CustomerId())
                .email(new Email("customerA@example.com")).build();
        Customer customerB = CustomerTestDataBuilder.existingCustomer()
                .id(new CustomerId())
                .email(new Email("customerB@example.com")).build();
        customers.add(customerA);
        customers.add(customerB);

        Order orderForCustomerB = OrderTestDataBuilder.anOrder()
                .customerId(customerB.id())
                .status(OrderStatus.READY)
                .build();

        orders.add(orderForCustomerB);

        Assertions.assertThatExceptionOfType(OrderNotBelongsToCustomerException.class)
                .isThrownBy(() -> loyaltyPointsService.addLoyaltyPoints(customerA.id().value(),
                        orderForCustomerB.id().toString()));
    }

    @Test
    void shouldThrowCantAddLoyaltyPointsOrderIsNotReadyWhenOrderIsNotReady() {
        Customer customer = CustomerTestDataBuilder.brandNewCustomer().build();
        customers.add(customer);

        Order order = OrderTestDataBuilder.anOrder()
                .customerId(customer.id())
                .status(OrderStatus.PLACED)
                .build();
        orders.add(order);

        Assertions.assertThatExceptionOfType(CantAddLoyaltyPointsOrderIsNotReady.class)
                .isThrownBy(() -> loyaltyPointsService.addLoyaltyPoints(customer.id().value(), order.id().toString()));
    }

    @Test
    void shouldNotAddLoyaltyPointsWhenOrderAmountIsLessThanThreshold() {
        Customer customer = CustomerTestDataBuilder.brandNewCustomer().build();
        customers.add(customer);

        Order order = OrderTestDataBuilder.anOrder()
                .customerId(customer.id())
                .status(OrderStatus.DRAFT)
                .withItems(false)
                .build();
        Product product = ProductTestDataBuilder.aProduct().price(new Money("500")).build();

        order.addItem(product, new Quantity(1));
        order.place();
        order.markAsPaid();
        order.markAsReady();

        orders.add(order);

        loyaltyPointsService.addLoyaltyPoints(customer.id().value(), order.id().toString());

        Customer updatedCustomer = customers.ofId(customer.id()).orElseThrow();
        Assertions.assertThat(updatedCustomer).isNotNull();
        Assertions.assertThat(updatedCustomer.loyaltyPoints()).isEqualTo(LoyaltyPoints.ZERO);
    }
}
