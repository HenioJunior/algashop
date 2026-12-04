package com.henio.algashop.ordering.infrastructure.persistence.shoppingcart;

import com.henio.algashop.ordering.domain.model.shoppingcart.ShoppingCart;
import com.henio.algashop.ordering.domain.model.shoppingcart.ShoppingCartItem;
import com.henio.algashop.ordering.infrastructure.persistence.customer.CustomerPersistenceEntity;
import com.henio.algashop.ordering.infrastructure.persistence.customer.CustomerPersistenceEntityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class ShoppingCartPersistenceAssembler {

    private final CustomerPersistenceEntityRepository customerPersistenceEntityRepository;

    public ShoppingCartPersistenceEntity fromDomain(ShoppingCart shoppingCart) {
        ShoppingCartPersistenceEntity entity = ShoppingCartPersistenceEntity.builder()
                .id(shoppingCart.id().value())
                .customer(getCustomerById(shoppingCart))
                .totalAmount(shoppingCart.totalAmount().value())
                .totalItems(shoppingCart.totalItems().value())
                .createdAt(shoppingCart.createdAt())
                .version(shoppingCart.version())
                .build();

        entity.addItem(toItemsEntities(shoppingCart.items()));
        entity.addEvents(shoppingCart.domainEvents());

        return entity;
    }

    public void merge(ShoppingCartPersistenceEntity entity,
                      ShoppingCart shoppingCart) {
        entity.setId(shoppingCart.id().value());
        entity.setCustomer(getCustomerById(shoppingCart));
        entity.setTotalAmount(shoppingCart.totalAmount().value());
        entity.setTotalItems(shoppingCart.totalItems().value());
        entity.setCreatedAt(shoppingCart.createdAt());

        mergeItems(entity, shoppingCart);

        entity.addEvents(shoppingCart.domainEvents());
    }

    private void mergeItems(
            ShoppingCartPersistenceEntity entity,
            ShoppingCart shoppingCart
    ) {
        Set<UUID> domainItemIds = shoppingCart.items().stream()
                .map(item -> item.id().value())
                .collect(Collectors.toSet());

        entity.getItems().removeIf(
                persistenceItem -> !domainItemIds.contains(persistenceItem.getId())
        );

        shoppingCart.items().forEach(domainItem -> entity.getItems().stream()
                .filter(persistenceItem ->
                        persistenceItem.getId().equals(
                                domainItem.id().value()
                        )
                )
                .findFirst()
                .ifPresentOrElse(
                        persistenceItem ->
                                mergeItem(persistenceItem, domainItem),
                        () -> entity.addItem(
                                mergeItem(
                                        new ShoppingCartItemPersistenceEntity(),
                                        domainItem
                                )
                        )
                ));
    }

    private CustomerPersistenceEntity getCustomerById(ShoppingCart shoppingCart) {
        return customerPersistenceEntityRepository.getReferenceById(shoppingCart.customerId().value());
    }

    private Set<ShoppingCartItemPersistenceEntity> toItemsEntities(
            Set<ShoppingCartItem> source
    ) {
        return source.stream()
                .map(item -> this.mergeItem(
                        new ShoppingCartItemPersistenceEntity(),
                        item
                ))
                .collect(Collectors.toSet());
    }

    private ShoppingCartItemPersistenceEntity mergeItem(ShoppingCartItemPersistenceEntity persistenceEntity, ShoppingCartItem shoppingCartItem
    ) {
        persistenceEntity.setId(shoppingCartItem.id().value());
        persistenceEntity.setProductId(shoppingCartItem.productId().value());
        persistenceEntity.setProductName(shoppingCartItem.productName().value());
        persistenceEntity.setPrice(shoppingCartItem.price().value());
        persistenceEntity.setQuantity(shoppingCartItem.quantity().value());
        persistenceEntity.setAvailable(shoppingCartItem.isAvailable());
        persistenceEntity.setTotalAmount(shoppingCartItem.totalAmount().value());
        return persistenceEntity;
    }
}
