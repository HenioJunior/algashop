package com.henio.algashop.ordering.infrastructure.persistence.shoppingcart;


import com.henio.algashop.ordering.domain.model.customer.Customer;
import com.henio.algashop.ordering.domain.model.customer.CustomerTestDataBuilder;
import com.henio.algashop.ordering.domain.model.shoppingcart.ShoppingCart;
import com.henio.algashop.ordering.domain.model.shoppingcart.ShoppingCartId;
import com.henio.algashop.ordering.domain.model.shoppingcart.ShoppingCartTestDataBuilder;
import com.henio.algashop.ordering.domain.model.shoppingcart.exception.ShoppingCartNotFoundException;
import com.henio.algashop.ordering.infrastructure.persistence.SpringDataAuditingConfig;
import com.henio.algashop.ordering.infrastructure.persistence.customer.CustomerPersistenceAssembler;
import com.henio.algashop.ordering.infrastructure.persistence.customer.CustomerPersistenceDisassembler;
import com.henio.algashop.ordering.infrastructure.persistence.customer.CustomersPersistenceAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({
        ShoppingCartsPersistenceAdapter.class,
        ShoppingCartPersistenceAssembler.class,
        ShoppingCartPersistenceDisassembler.class,
        CustomersPersistenceAdapter.class,
        CustomerPersistenceAssembler.class,
        CustomerPersistenceDisassembler.class,
        SpringDataAuditingConfig.class
})
class ShoppingCartsPersistenceAdapterIT {

    private static final ShoppingCartId EXISTING_SHOPPING_CART_ID =
            new ShoppingCartId(
                    UUID.fromString("4f31582a-66e6-4601-a9d3-ff608c2d4461")
            );

    private final ShoppingCartsPersistenceAdapter persistenceAdapter;
    private final CustomersPersistenceAdapter customersPersistenceAdapter;
    private final ShoppingCartPersistenceEntityRepository entityRepository;

    private Customer validCustomer;
    @Autowired
    private ShoppingCartsPersistenceAdapter shoppingCartsPersistenceAdapter;

    @Autowired
    public ShoppingCartsPersistenceAdapterIT(ShoppingCartsPersistenceAdapter persistenceAdapter, CustomersPersistenceAdapter customersPersistenceAdapter, ShoppingCartPersistenceEntityRepository entityRepository) {
        this.persistenceAdapter = persistenceAdapter;
        this.customersPersistenceAdapter = customersPersistenceAdapter;
        this.entityRepository = entityRepository;
    }

    @BeforeEach
    public void setup() {
        validCustomer = CustomerTestDataBuilder.brandNewCustomer().build();
        customersPersistenceAdapter.add(validCustomer);

    }

    @Test
    public void shouldAddAndFindShoppingCart() {
        ShoppingCart shoppingCart = ShoppingCartTestDataBuilder
                .aShoppingCart()
                .customerId(validCustomer.id())
                .build();
        assertThat(shoppingCart.version()).isNull();

        persistenceAdapter.add(shoppingCart);

        assertThat(shoppingCart.version()).isNotNull().isEqualTo(0L);

        ShoppingCart foundCart = persistenceAdapter.ofId(shoppingCart.id()).orElseThrow();
        assertThat(foundCart).isNotNull();
        assertThat(foundCart.id()).isEqualTo(shoppingCart.id());
        assertThat(foundCart.totalItems().value()).isEqualTo(3);
    }

    @Test
    public void shouldRemoveShoppingCartById() {
        assertThat(persistenceAdapter.exists(EXISTING_SHOPPING_CART_ID))
                .isTrue();

        persistenceAdapter.remove(EXISTING_SHOPPING_CART_ID);

        assertThat(persistenceAdapter.exists(EXISTING_SHOPPING_CART_ID))
                .isFalse();

        assertThat(entityRepository.findById(
                EXISTING_SHOPPING_CART_ID.value()))
                .isEmpty();
    }

    @Test
    public void shouldRemoveShoppingCartByEntity() {

        ShoppingCart shoppingCart = shoppingCartsPersistenceAdapter.ofId(EXISTING_SHOPPING_CART_ID)
                .orElseThrow(() -> new ShoppingCartNotFoundException(EXISTING_SHOPPING_CART_ID));

        persistenceAdapter.remove(shoppingCart);

        assertThat(persistenceAdapter.exists(shoppingCart.id())).isFalse();
    }

    @Test
    public void shouldFindShoppingCartByCustomerId() {
        ShoppingCart foundCart = persistenceAdapter
                .ofCustomer(CustomerTestDataBuilder.DEFAULT_CUSTOMER_ID)
                .orElseThrow();

        assertThat(foundCart.customerId())
                .isEqualTo(CustomerTestDataBuilder.DEFAULT_CUSTOMER_ID);

        assertThat(foundCart.id())
                .isEqualTo(EXISTING_SHOPPING_CART_ID);
    }

    @Test
    public void shouldCorrectlyCountShoppingCarts() {
        long initialCount = persistenceAdapter.count();

        Customer customer = validCustomer;

        ShoppingCart cart1 = ShoppingCartTestDataBuilder
                .aShoppingCart()
                .customerId(customer.id())
                .build();
        persistenceAdapter.add(cart1);

        Customer otherCustomer = CustomerTestDataBuilder.brandNewCustomer().build();
        customersPersistenceAdapter.add(otherCustomer);

        ShoppingCart cart2 = ShoppingCartTestDataBuilder
                .aShoppingCart()
                .customerId(otherCustomer.id())
                .build();
        persistenceAdapter.add(cart2);

        long finalCount = persistenceAdapter.count();

        assertThat(finalCount).isEqualTo(initialCount + 2);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Sql(scripts = "classpath:db/testData/afterMigrate.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
    public void shouldAddAndFindWhenNoTransaction() {
        ShoppingCart shoppingCart = ShoppingCartTestDataBuilder
                .aShoppingCart()
                .customerId(validCustomer.id())
                .build();

        persistenceAdapter.add(shoppingCart);

        ShoppingCart foundCart = persistenceAdapter
                .ofId(shoppingCart.id())
                .orElseThrow();

        assertThat(foundCart.id())
                .isEqualTo(shoppingCart.id());

        assertThat(foundCart.customerId())
                .isEqualTo(validCustomer.id());

        assertThat(foundCart.totalItems().value())
                .isEqualTo(3);
    }
}