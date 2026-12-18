package com.henio.algashop.ordering.application.shoppingcart.management;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.henio.algashop.ordering.application.shoppingcart.notification.*;
import com.henio.algashop.ordering.domain.model.commons.Money;
import com.henio.algashop.ordering.domain.model.commons.Quantity;
import com.henio.algashop.ordering.domain.model.customer.Customer;
import com.henio.algashop.ordering.domain.model.customer.CustomerTestDataBuilder;
import com.henio.algashop.ordering.domain.model.customer.Customers;
import com.henio.algashop.ordering.domain.model.customer.exception.CustomerAlreadyHaveShoppingCartException;
import com.henio.algashop.ordering.domain.model.customer.exception.CustomerNotFoundException;
import com.henio.algashop.ordering.domain.model.product.*;
import com.henio.algashop.ordering.domain.model.shared.IdGenerator;
import com.henio.algashop.ordering.domain.model.shoppingcart.*;
import com.henio.algashop.ordering.domain.model.shoppingcart.event.*;
import com.henio.algashop.ordering.domain.model.shoppingcart.exception.ShoppingCartNotFoundException;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
@RecordApplicationEvents
class ShoppingCartManagementApplicationServiceIT {

    private static WireMockServer wireMockProductCatalog;

    @Autowired
    private ShoppingCartManagementApplicationService service;

    @Autowired
    private ShoppingCarts shoppingCarts;

    @Autowired
    private Customers customers;

    @Autowired
    private ApplicationEvents applicationEvents;

    @MockitoBean
    private ShoppingCartNotificationService shoppingCartNotificationService;

    @BeforeAll
    static void startWireMock() {
        wireMockProductCatalog = new WireMockServer(
                options()
                        .port(8783)
                        .http2PlainDisabled(true)
                        .globalTemplating(true)
        );

        wireMockProductCatalog.start();
    }

    @BeforeEach
    void setup() {
        wireMockProductCatalog.resetAll();
    }

    @AfterAll
    static void stopWireMock() {
        if (wireMockProductCatalog != null) {
            wireMockProductCatalog.stop();
        }
    }

    @Test
    void shouldAddItemToShoppingCartSuccessfully() {
        ShoppingCart shoppingCart = createShoppingCart();

        UUID productId = IdGenerator.generateTimeBasedUUID();
        stubProduct(productId, true);

        service.addItem(createItemInput(shoppingCart, productId, 2));

        ShoppingCart updatedCart = findShoppingCart(shoppingCart);

        assertThat(updatedCart.items())
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.productId().value())
                            .isEqualTo(productId);

                    assertThat(item.quantity())
                            .isEqualTo(new Quantity(2));
                });

        assertThat(applicationEvents.stream(
                ShoppingCartItemAddedEvent.class))
                .hasSize(1);

        Mockito.verify(shoppingCartNotificationService)
                .notifyShoppingCartItemAdded(
                        Mockito.any(NotifyShoppingCartItemAddedInput.class)
                );
    }

    @Test
    void shouldThrowShoppingCartNotFoundExceptionWhenAddingItemToNonExistingShoppingCart() {
        UUID nonExistingCartId = IdGenerator.generateTimeBasedUUID();
        UUID productId = IdGenerator.generateTimeBasedUUID();

        stubProduct(productId, true);

        ShoppingCartItemInput input = ShoppingCartItemInput.builder()
                .shoppingCartId(nonExistingCartId)
                .productId(productId)
                .quantity(1)
                .build();

        assertThatExceptionOfType(ShoppingCartNotFoundException.class)
                .isThrownBy(() -> service.addItem(input));
    }

    @Test
    void shouldThrowProductNotFoundExceptionWhenAddingNonExistingProduct() {
        ShoppingCart shoppingCart = createShoppingCart();

        UUID productId = IdGenerator.generateTimeBasedUUID();
        stubProductNotFound(productId);

        ShoppingCartItemInput input =
                createItemInput(shoppingCart, productId, 1);

        assertThatExceptionOfType(ProductNotFoundException.class)
                .isThrownBy(() -> service.addItem(input));
    }

    @Test
    void shouldThrowProductOutOfStockExceptionWhenAddingOutOfStockProduct() {
        ShoppingCart shoppingCart = createShoppingCart();

        UUID productId = IdGenerator.generateTimeBasedUUID();
        stubProduct(productId, false);

        ShoppingCartItemInput input =
                createItemInput(shoppingCart, productId, 1);

        assertThatExceptionOfType(ProductOutOfStockException.class)
                .isThrownBy(() -> service.addItem(input));
    }

    @Test
    void shouldEmptyShoppingCartSuccessfully() {
        ShoppingCart shoppingCart = createShoppingCartWithItem();

        applicationEvents.clear();

        service.empty(shoppingCart.id().value());

        ShoppingCart updatedCart = findShoppingCart(shoppingCart);

        assertEmptyShoppingCart(updatedCart);

        assertThat(applicationEvents.stream(
                ShoppingCartEmptiedEvent.class))
                .hasSize(1);

        Mockito.verify(shoppingCartNotificationService)
                .notifyShoppingCartEmptied(
                        Mockito.any(NotifyShoppingCartEmptiedInput.class)
                );
    }

    @Test
    void shouldRemoveItemFromShoppingCartSuccessfully() {
        ShoppingCart shoppingCart = createShoppingCartWithItem();

        ShoppingCart cartWithItem = findShoppingCart(shoppingCart);

        ShoppingCartItem item = cartWithItem.items()
                .iterator()
                .next();

        applicationEvents.clear();

        service.removeItem(
                shoppingCart.id().value(),
                item.id().value()
        );

        ShoppingCart updatedCart = findShoppingCart(shoppingCart);

        assertEmptyShoppingCart(updatedCart);

        assertThat(applicationEvents.stream(
                ShoppingCartItemRemovedEvent.class))
                .hasSize(1);

        Mockito.verify(shoppingCartNotificationService)
                .notifyShoppingCartItemRemoved(
                        Mockito.any(NotifyShoppingCartItemRemovedInput.class)
                );
    }

    @Test
    void shouldCreateNewShoppingCartForExistingCustomer() {
        Customer customer = createCustomer();

        ShoppingCartId shoppingCartId =
                service.createNew(customer.id().value());

        assertThat(shoppingCarts.ofId(shoppingCartId))
                .hasValueSatisfying(cart -> {
                    assertThat(cart.customerId())
                            .isEqualTo(customer.id());

                    assertThat(cart.isEmpty()).isTrue();
                });

        assertThat(applicationEvents.stream(
                ShoppingCartCreatedEvent.class))
                .hasSize(1);

        Mockito.verify(shoppingCartNotificationService)
                .notifyShoppingCartCreated(
                        Mockito.any(NotifyShoppingCartCreatedInput.class)
                );
    }

    @Test
    void shouldThrowCustomerNotFoundExceptionWhenCreatingNewShoppingCartForNonExistingCustomer() {
        assertThatExceptionOfType(CustomerNotFoundException.class)
                .isThrownBy(() -> service.createNew(UUID.randomUUID()));
    }

    @Test
    void shouldThrowCustomerAlreadyHaveShoppingCartExceptionWhenCreatingNewShoppingCartForCustomerWithExistingCart() {
        ShoppingCart shoppingCart = createShoppingCart();

        assertThatExceptionOfType(CustomerAlreadyHaveShoppingCartException.class)
                .isThrownBy(() ->
                        service.createNew(shoppingCart.customerId().value()));
    }

    private Customer createCustomer() {
        Customer customer = CustomerTestDataBuilder
                .brandNewCustomer()
                .build();

        customers.add(customer);

        return customer;
    }

    private ShoppingCart createShoppingCart() {
        Customer customer = createCustomer();

        ShoppingCart shoppingCart =
                ShoppingCart.startShopping(customer.id());

        shoppingCarts.add(shoppingCart);

        return shoppingCart;
    }

    private ShoppingCart createShoppingCartWithItem() {
        ShoppingCart shoppingCart = createShoppingCart();

        UUID productId = IdGenerator.generateTimeBasedUUID();

        stubProduct(productId, true);

        service.addItem(createItemInput(shoppingCart, productId, 2));

        return shoppingCart;
    }

    private ShoppingCartItemInput createItemInput(
            ShoppingCart shoppingCart,
            UUID productId,
            int quantity) {

        return ShoppingCartItemInput.builder()
                .shoppingCartId(shoppingCart.id().value())
                .productId(productId)
                .quantity(quantity)
                .build();
    }

    private ShoppingCart findShoppingCart(ShoppingCart shoppingCart) {
        return shoppingCarts.ofId(shoppingCart.id())
                .orElseThrow();
    }

    private void assertEmptyShoppingCart(ShoppingCart shoppingCart) {
        assertThat(shoppingCart.items()).isEmpty();
        assertThat(shoppingCart.totalItems()).isEqualTo(Quantity.ZERO);
        assertThat(shoppingCart.totalAmount()).isEqualTo(Money.ZERO);
    }

    private void stubProduct(UUID productId, boolean inStock) {
        wireMockProductCatalog.stubFor(
                get(urlEqualTo("/api/v1/products/" + productId))
                        .willReturn(okJson("""
                                {
                                  "id": "%s",
                                  "name": "Notebook",
                                  "brand": "Dell",
                                  "regularPrice": 1500.00,
                                  "salePrice": 1200.00,
                                  "inStock": %s,
                                  "enabled": true,
                                  "description": "Notebook Dell"
                                }
                                """.formatted(productId, inStock)))
        );
    }

    private void stubProductNotFound(UUID productId) {
        wireMockProductCatalog.stubFor(
                get(urlEqualTo("/api/v1/products/" + productId))
                        .willReturn(aResponse().withStatus(404))
        );
    }
}