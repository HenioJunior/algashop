package com.henio.algashop.ordering.infrastructure.persistence.order;

import com.henio.algashop.ordering.domain.model.order.Order;
import com.henio.algashop.ordering.domain.model.order.Orders;
import com.henio.algashop.ordering.domain.model.commons.Money;
import com.henio.algashop.ordering.domain.model.customer.CustomerId;
import com.henio.algashop.ordering.domain.model.order.OrderId;
import com.henio.algashop.ordering.infrastructure.persistence.AggregateVersionUpdater;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Transactional(readOnly = true)
@Component
public class OrdersPersistenceAdapter implements Orders {

    private final OrderPersistenceEntityRepository persistenceRepository;
    private final OrderPersistenceEntityAssembler assembler;
    private final OrderPersistenceEntityDisassembler disassembler;

    public OrdersPersistenceAdapter(OrderPersistenceEntityRepository persistenceRepository, OrderPersistenceEntityAssembler assembler,
                                    OrderPersistenceEntityDisassembler disassembler) {
        this.persistenceRepository = persistenceRepository;
        this.assembler = assembler;
        this.disassembler = disassembler;
    }

    @Override
    public Optional<Order> ofId(OrderId orderId) {
        Optional<OrderPersistenceEntity> possibleEntity = persistenceRepository.findById(orderId.value().toLong());
        return possibleEntity.map(disassembler::toDomainEntity);
    }


    @Transactional
    @Override
    public void add(Order aggregateRoot) {
        Objects.requireNonNull(
                aggregateRoot,
                "Order is required");

        long orderId = aggregateRoot.id()
                .value()
                .toLong();

        persistenceRepository.findById(orderId)
                .ifPresentOrElse(
                        entity -> update(aggregateRoot, entity),
                        () -> insert(aggregateRoot)
                );

        aggregateRoot.clearDomainEvents();
    }

    @Override
    public long count() {
        return persistenceRepository.count();
    }

    @Override
    public boolean exists(OrderId orderId) {
        return persistenceRepository.existsById(orderId.value().toLong());
    }

    @Override
    public List<Order> placedByCustomerInYear(CustomerId customerId, Year year) {
        List<OrderPersistenceEntity> entities = persistenceRepository.placedByCustomerInYear(
                customerId.value(), year.getValue());

        return entities.stream().map(disassembler::toDomainEntity).toList();
    }

    @Override
    public long salesQuantityByCustomerInYear(CustomerId customerId, Year year) {
        return persistenceRepository.salesQuantityByCustomerInYear(customerId.value(), year.getValue());
    }

    @Override
    public Money totalSoldForCustomer(CustomerId customerId) {
        return new Money(persistenceRepository.totalSoldForCustomer(customerId.value()));
    }

    private void update(Order aggregateRoot, OrderPersistenceEntity entity) {
        checkVersion(aggregateRoot, entity);

        assembler.merge(entity, aggregateRoot);

        persistenceRepository.saveAndFlush(entity);

        AggregateVersionUpdater.update(
                aggregateRoot,
                entity.getVersion()
        );
    }

    private void insert(Order aggregateRoot) {
        OrderPersistenceEntity entity = assembler.fromDomain(aggregateRoot);
        persistenceRepository.saveAndFlush(entity);
        AggregateVersionUpdater.update(
                aggregateRoot,
                entity.getVersion()
        );
    }

    private void checkVersion(
            Order aggregateRoot,
            OrderPersistenceEntity entity
    ) {
        if (!Objects.equals(
                aggregateRoot.version(),
                entity.getVersion()
        )) {
            throw new ObjectOptimisticLockingFailureException(
                    Order.class,
                    aggregateRoot.id()
            );
        }
    }
}
