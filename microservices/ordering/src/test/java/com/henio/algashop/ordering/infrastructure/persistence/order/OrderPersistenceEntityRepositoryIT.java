package com.henio.algashop.ordering.infrastructure.persistence.order;

import com.henio.algashop.ordering.domain.model.customer.CustomerTestDataBuilder;
import com.henio.algashop.ordering.infrastructure.persistence.SpringDataAuditingConfig;
import com.henio.algashop.ordering.infrastructure.persistence.customer.CustomerPersistenceEntity;
import com.henio.algashop.ordering.infrastructure.persistence.customer.CustomerPersistenceEntityRepository;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;


@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(SpringDataAuditingConfig.class)
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class OrderPersistenceEntityRepositoryIT {

    private final OrderPersistenceEntityRepository orderPersistenceEntityRepository;
    private final CustomerPersistenceEntityRepository customerRepository;


    @Test
    void shouldPersistOrder(){
        OrderPersistenceEntity entity = newOrderWithPersistedCustomer();
        long orderId = entity.getId();

        orderPersistenceEntityRepository.saveAndFlush(entity);
        assertThat(orderPersistenceEntityRepository.existsById(orderId)).isTrue();

        OrderPersistenceEntity savedEntity = orderPersistenceEntityRepository.findById(orderId).orElseThrow();
        assertThat(savedEntity.getItems()).isNotEmpty();
    }

    @Test
    void shouldCountOrders(){
        long initialCount = orderPersistenceEntityRepository.count();

        OrderPersistenceEntity entity = newOrderWithPersistedCustomer();

        orderPersistenceEntityRepository.saveAndFlush(entity);

        assertThat(orderPersistenceEntityRepository.count())
                .isEqualTo(initialCount + 1);
    }

    @Test
    void shouldSetAuditingValues() {
        OrderPersistenceEntity entity = newOrderWithPersistedCustomer();
        entity = orderPersistenceEntityRepository.saveAndFlush(entity);

        assertThat(entity.getCreatedByUserId()).isNotNull();
        assertThat(entity.getLastModifiedAt()).isNotNull();
        assertThat(entity.getLastModifiedByUserId()).isNotNull();
    }

    private OrderPersistenceEntity newOrderWithPersistedCustomer() {
        CustomerPersistenceEntity customer = customerRepository
                .findById(CustomerTestDataBuilder.DEFAULT_CUSTOMER_ID.value())
                .orElseThrow();

        return OrderPersistenceEntityTestDataBuilder.existingOrderBuilder()
                .customer(customer)
                .build();
    }
}