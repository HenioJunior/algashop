package com.henio.algashop.ordering.application.checkout;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.henio.algashop.ordering.domain.model.commons.Quantity;
import com.henio.algashop.ordering.domain.model.customer.CustomerId;
import com.henio.algashop.ordering.domain.model.order.OrderId;
import com.henio.algashop.ordering.domain.model.order.OrderStatus;
import com.henio.algashop.ordering.domain.model.order.Orders;
import com.henio.algashop.ordering.domain.model.order.event.OrderPlacedEvent;
import com.henio.algashop.ordering.domain.model.product.Product;
import com.henio.algashop.ordering.domain.model.product.ProductTestDataBuilder;
import com.henio.algashop.ordering.domain.model.shoppingcart.ShoppingCart;
import com.henio.algashop.ordering.domain.model.shoppingcart.ShoppingCartId;
import com.henio.algashop.ordering.domain.model.shoppingcart.ShoppingCartTestDataBuilder;
import com.henio.algashop.ordering.domain.model.shoppingcart.ShoppingCarts;
import com.henio.algashop.ordering.domain.model.shoppingcart.exception.ShoppingCartCantProceedToCheckoutException;
import com.henio.algashop.ordering.domain.model.shoppingcart.exception.ShoppingCartNotFoundException;
import com.henio.algashop.ordering.infrastructure.persistence.customer.CustomerPersistenceEntity;
import com.henio.algashop.ordering.infrastructure.persistence.customer.CustomerPersistenceEntityRepository;
import com.henio.algashop.ordering.infrastructure.persistence.customer.CustomerPersistenceEntityTestDataBuilder;
import io.hypersistence.tsid.TSID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

import java.math.BigDecimal;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

@SpringBootTest
@RecordApplicationEvents
class CheckoutApplicationServiceIT {

    @Autowired
    private CheckoutApplicationService service;

    @Autowired
    private Orders orders;

    @Autowired
    private ShoppingCarts shoppingCarts;

    @Autowired
    private CustomerPersistenceEntityRepository customerRepository;

    @Autowired
    private ApplicationEvents applicationEvents;

    private CustomerPersistenceEntity customerPersistenceEntity;

    private WireMockServer rapidexWireMock;

    @BeforeEach
    void setup() {
        initWireMock();
        stubRapidex();

        customerPersistenceEntity =
                CustomerPersistenceEntityTestDataBuilder
                        .aCustomer()
                        .build();

        customerRepository.saveAndFlush(customerPersistenceEntity);
    }

    @AfterEach
    void tearDown() {
        if (rapidexWireMock != null) {
            rapidexWireMock.stop();
        }
    }

    @Test
    void shouldCheckout() {

        Product product = ProductTestDataBuilder.aProduct()
                .inStock(true)
                .build();

        ShoppingCart shoppingCart = createEmptyShoppingCart();

        shoppingCart.addItem(product, new Quantity(1));

        shoppingCarts.add(shoppingCart);

        CheckoutInput input = CheckoutInputTestDataBuilder
                .aCheckoutInput()
                .shoppingCartId(shoppingCart.id().value())
                .build();

        String orderId = service.checkout(input);

        assertThat(orderId).isNotBlank();

        OrderId createdOrderId = new OrderId(TSID.from(orderId));

        assertThat(orders.ofId(createdOrderId))
                .hasValueSatisfying(order -> {
                    assertThat(order.status())
                            .isEqualTo(OrderStatus.PLACED);

                    assertThat(order.totalAmount().value())
                            .isGreaterThan(BigDecimal.ZERO);

                    assertThat(order.items())
                            .hasSize(1);

                    assertThat(order.totalItems())
                            .isEqualTo(new Quantity(1));
                });

        assertThat(shoppingCarts.ofId(shoppingCart.id()))
                .hasValueSatisfying(cart ->
                        assertThat(cart.isEmpty()).isTrue()
                );

        assertThat(applicationEvents.stream(OrderPlacedEvent.class))
                .hasSize(1);

        rapidexWireMock.verify(
                postRequestedFor(urlEqualTo("/api/delivery-cost"))
        );
    }

    @Test
    void shouldThrowShoppingCartNotFoundExceptionWhenCheckoutWithNonExistingShoppingCart() {
        ShoppingCartId nonExistingShoppingCartId =
                new ShoppingCartId(UUID.randomUUID());

        CheckoutInput input = CheckoutInputTestDataBuilder
                .aCheckoutInput()
                .shoppingCartId(nonExistingShoppingCartId.value())
                .build();

        assertThatExceptionOfType(ShoppingCartNotFoundException.class)
                .isThrownBy(() -> service.checkout(input));
    }

    @Test
    void shouldThrowShoppingCartCantProceedToCheckoutExceptionWhenCartIsEmpty() {
        ShoppingCart shoppingCart = createEmptyShoppingCart();

        shoppingCarts.add(shoppingCart);

        CheckoutInput input = CheckoutInputTestDataBuilder
                .aCheckoutInput()
                .shoppingCartId(shoppingCart.id().value())
                .build();

        assertThatExceptionOfType(
                ShoppingCartCantProceedToCheckoutException.class
        ).isThrownBy(() -> service.checkout(input));
    }

    @Test
    void shouldThrowShoppingCartCantProceedToCheckoutExceptionWhenCartContainsUnavailableItems() {
        Product product = ProductTestDataBuilder.aProduct()
                .inStock(true)
                .build();

        Product unavailableProduct = ProductTestDataBuilder.aProduct()
                .id(product.id())
                .inStock(false)
                .build();

        ShoppingCart shoppingCart = createEmptyShoppingCart();

        shoppingCart.addItem(product, new Quantity(1));
        shoppingCart.refreshItem(unavailableProduct);

        shoppingCarts.add(shoppingCart);

        CheckoutInput input = CheckoutInputTestDataBuilder
                .aCheckoutInput()
                .shoppingCartId(shoppingCart.id().value())
                .build();

        assertThatExceptionOfType(
                ShoppingCartCantProceedToCheckoutException.class
        ).isThrownBy(() -> service.checkout(input));
    }

    private ShoppingCart createEmptyShoppingCart() {
        return ShoppingCartTestDataBuilder
                .aShoppingCart()
                .customerId(new CustomerId(
                        customerPersistenceEntity.getId()
                ))
                .withoutItems()
                .build();
    }

    private void initWireMock() {
        rapidexWireMock = new WireMockServer(
                options()
                        .port(8782)
                        .http2PlainDisabled(true)
                        .globalTemplating(true)
        );

        rapidexWireMock.start();
    }

    private void stubRapidex() {
        rapidexWireMock.stubFor(
                post(urlEqualTo("/api/delivery-cost"))
                        .willReturn(okJson("""
                                {
                                    "deliveryCost": 10.00,
                                    "estimatedDaysToDeliver": 3
                                }
                                """))
        );
    }
}