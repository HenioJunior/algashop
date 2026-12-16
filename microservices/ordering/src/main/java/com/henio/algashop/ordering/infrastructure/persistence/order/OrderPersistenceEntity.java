package com.henio.algashop.ordering.infrastructure.persistence.order;

import com.henio.algashop.ordering.infrastructure.persistence.customer.CustomerPersistenceEntity;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.domain.AbstractAggregateRoot;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;

@Entity
@Table(name = "orders")
@Data
@NoArgsConstructor
@ToString(of = "id")
@EqualsAndHashCode(onlyExplicitlyIncluded = true, callSuper = false)
@EntityListeners(AuditingEntityListener.class)
public class OrderPersistenceEntity
        extends AbstractAggregateRoot<OrderPersistenceEntity> {

    @Id
    @EqualsAndHashCode.Include
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "customer_id")
    private CustomerPersistenceEntity customer;

    private BigDecimal totalAmount;
    private Integer totalItems;
    private String status;
    private String paymentMethod;
    private UUID creditCardId;

    private OffsetDateTime placedAt;
    private OffsetDateTime paidAt;
    private OffsetDateTime canceledAt;
    private OffsetDateTime readyAt;

    @CreatedBy
    private UUID createdByUserId;
    @LastModifiedDate
    private OffsetDateTime lastModifiedAt;
    @LastModifiedBy
    private UUID lastModifiedByUserId;

    @Version
    private Long version;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "firstName", column = @Column(name = "billing_first_name")),
            @AttributeOverride(name = "lastName", column = @Column(name = "billing_last_name")),
            @AttributeOverride(name = "document", column = @Column(name = "billing_document")),
            @AttributeOverride(name = "email", column = @Column(name = "billing_email")),
            @AttributeOverride(name = "phone", column = @Column(name = "billing_phone")),
            @AttributeOverride(name = "address.street", column = @Column(name = "billing_address_street")),
            @AttributeOverride(name = "address.number", column = @Column(name = "billing_address_number")),
            @AttributeOverride(name = "address.complement", column = @Column(name = "billing_address_complement")),
            @AttributeOverride(name = "address.neighborhood", column = @Column(name = "billing_address_neighborhood")),
            @AttributeOverride(name = "address.city", column = @Column(name = "billing_address_city")),
            @AttributeOverride(name = "address.state", column = @Column(name = "billing_address_state")),
            @AttributeOverride(name = "address.zipCode", column = @Column(name = "billing_address_zipCode"))
    })
    private BillingEmbeddable billing;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "cost", column = @Column(name = "shipping_cost")),
            @AttributeOverride(name = "expectedDate", column = @Column(name = "shipping_expected_date")),
            @AttributeOverride(name = "recipient.firstName", column = @Column(name = "shipping_recipient_first_name")),
            @AttributeOverride(name = "recipient.lastName", column = @Column(name = "shipping_recipient_last_name")),
            @AttributeOverride(name = "recipient.document", column = @Column(name = "shipping_recipient_document")),
            @AttributeOverride(name = "recipient.phone", column = @Column(name = "shipping_recipient_phone")),
            @AttributeOverride(name = "address.street", column = @Column(name = "shipping_address_street")),
            @AttributeOverride(name = "address.number", column = @Column(name = "shipping_address_number")),
            @AttributeOverride(name = "address.complement", column = @Column(name = "shipping_address_complement")),
            @AttributeOverride(name = "address.neighborhood", column = @Column(name = "shipping_address_neighborhood")),
            @AttributeOverride(name = "address.city", column = @Column(name = "shipping_address_city")),
            @AttributeOverride(name = "address.state", column = @Column(name = "shipping_address_state")),
            @AttributeOverride(name = "address.zipCode", column = @Column(name = "shipping_address_zipCode"))
    })
    private ShippingEmbeddable shipping;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<OrderItemPersistenceEntity> items = new HashSet<>();

    @Builder
    public OrderPersistenceEntity(
            Long id,
            CustomerPersistenceEntity customer,
            BigDecimal totalAmount,
            Integer totalItems,
            String status,
            String paymentMethod,
            UUID creditCardId,
            OffsetDateTime placedAt,
            OffsetDateTime paidAt,
            OffsetDateTime canceledAt,
            OffsetDateTime readyAt,
            UUID createdByUserId,
            OffsetDateTime lastModifiedAt,
            UUID lastModifiedByUserId,
            Long version,
            BillingEmbeddable billing,
            ShippingEmbeddable shipping,
            Set<OrderItemPersistenceEntity> items
    ) {
        this.id = id;
        this.customer = customer;
        this.totalAmount = totalAmount;
        this.totalItems = totalItems;
        this.status = status;
        this.paymentMethod = paymentMethod;
        this.creditCardId = creditCardId;
        this.placedAt = placedAt;
        this.paidAt = paidAt;
        this.canceledAt = canceledAt;
        this.readyAt = readyAt;
        this.createdByUserId = createdByUserId;
        this.lastModifiedAt = lastModifiedAt;
        this.lastModifiedByUserId = lastModifiedByUserId;
        this.version = version;
        this.billing = billing;
        this.shipping = shipping;
        this.replaceItems(items);
    }

    public void replaceItems(Set<OrderItemPersistenceEntity> newItems) {
        items.clear();

        if (newItems == null) {
            return;
        }

        newItems.forEach(this::addItem);
    }

    private void addItem(OrderItemPersistenceEntity item) {
        item.setOrder(this);
        this.items.add(item);
    }

    public UUID getCustomerId() {
        return this.customer.getId();
    }

    public Collection<Object> getEvents() {
        return super.domainEvents();
    }

    public void addEvents(Collection<Object> events) {
        Objects.requireNonNull(events, "Events must not be null");
        events.forEach(this::registerEvent);
    }
}
