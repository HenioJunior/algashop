package com.henio.algashop.ordering.infrastructure.persistence.order;


import com.henio.algashop.ordering.domain.model.order.Order;
import com.henio.algashop.ordering.domain.model.order.OrderStatus;
import com.henio.algashop.ordering.domain.model.order.OrderTestDataBuilder;
import com.henio.algashop.ordering.infrastructure.persistence.customer.CustomerPersistenceAssembler;
import com.henio.algashop.ordering.infrastructure.persistence.customer.CustomersPersistenceAdapter;
import com.henio.algashop.ordering.infrastructure.persistence.SpringDataAuditingConfig;
import com.henio.algashop.ordering.infrastructure.persistence.customer.CustomerPersistenceDisassembler;
import lombok.RequiredArgsConstructor;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor(onConstructor_ = @Autowired)
@DataJpaTest
@Import({
        OrdersPersistenceAdapter.class,
        OrderPersistenceEntityAssembler.class,
        OrderItemPersistenceEntityAssembler.class,
        OrderPersistenceEntityDisassembler.class,
        OrderItemPersistenceEntityDisassembler.class,
        CustomersPersistenceAdapter.class,
        CustomerPersistenceAssembler.class,
        CustomerPersistenceDisassembler.class,
        SpringDataAuditingConfig.class
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.flyway.locations=classpath:db/migration, classpath:db/testData")
class OrdersPersistenceAdapterIT {

    private final OrdersPersistenceAdapter persistenceAdapter;
    private final OrderPersistenceEntityRepository entityRepository;

    @Test
    void shouldUpdateAndKeepPersistenceEntityState() {
        Order order = OrderTestDataBuilder.anOrder()
                .status(OrderStatus.PLACED)
                .build();

        long orderId = order.id().value().toLong();

        persistenceAdapter.add(order);

        OrderPersistenceEntity persistenceEntity = entityRepository
                .findById(orderId)
                .orElseThrow();

        Assertions.assertThat(persistenceEntity.getStatus())
                .isEqualTo(OrderStatus.PLACED.name());

        assertAuditFields(persistenceEntity);

        order = persistenceAdapter.ofId(order.id()).orElseThrow();
        order.markAsPaid();

        persistenceAdapter.add(order);

        persistenceEntity =
                entityRepository.findById(orderId).orElseThrow();

        Assertions.assertThat(persistenceEntity.getStatus())
                .isEqualTo(OrderStatus.PAID.name());

        assertAuditFields(persistenceEntity);
    }

    private void assertAuditFields(OrderPersistenceEntity entity) {
        Assertions.assertThat(entity.getCreatedByUserId()).isNotNull();
        Assertions.assertThat(entity.getLastModifiedAt()).isNotNull();
        Assertions.assertThat(entity.getLastModifiedByUserId()).isNotNull();
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void shouldAddFindAndNotFailWhenNoTransaction() {
        Order order = OrderTestDataBuilder.anOrder().build();
        persistenceAdapter.add(order);
        Assertions.assertThatNoException().isThrownBy(() -> persistenceAdapter.ofId(order.id()).orElseThrow());
    }
}