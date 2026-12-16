package com.henio.algashop.ordering.domain.model.order;

import com.henio.algashop.ordering.domain.model.order.event.OrderCanceledEvent;
import com.henio.algashop.ordering.domain.model.order.event.OrderPaidEvent;
import com.henio.algashop.ordering.domain.model.order.event.OrderPlacedEvent;
import com.henio.algashop.ordering.domain.model.order.event.OrderReadyEvent;
import com.henio.algashop.ordering.domain.model.order.exception.*;
import com.henio.algashop.ordering.domain.model.order.shipping.Shipping;
import com.henio.algashop.ordering.domain.model.shared.AbstractEventSourceEntity;
import com.henio.algashop.ordering.domain.model.shared.AggregateRoot;
import com.henio.algashop.ordering.domain.model.commons.Money;
import com.henio.algashop.ordering.domain.model.commons.Quantity;
import com.henio.algashop.ordering.domain.model.product.Product;
import com.henio.algashop.ordering.domain.model.customer.CustomerId;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

public class Order
        extends AbstractEventSourceEntity
        implements AggregateRoot<OrderId> {

    private final OrderId id;
    private final CustomerId customerId;

    private Money totalAmount;
    private Quantity totalItems;

    private OffsetDateTime placedAt;
    private OffsetDateTime paidAt;
    private OffsetDateTime canceledAt;
    private OffsetDateTime readyAt;

    private Billing billing;
    private Shipping shipping;

    private OrderStatus status;
    private PaymentMethod paymentMethod;

    private final Set<OrderItem> items;
    private Long version;

    private CreditCardId creditCardId;

    @Builder(
            builderClassName = "ExistingOrderBuilder",
            builderMethodName = "existing"
    )
    private Order(
            OrderId id,
            CustomerId customerId,
            Money totalAmount,
            Quantity totalItems,
            OffsetDateTime placedAt,
            OffsetDateTime paidAt,
            OffsetDateTime canceledAt,
            OffsetDateTime readyAt,
            Billing billing,
            Shipping shipping,
            OrderStatus status,
            PaymentMethod paymentMethod,
            Set<OrderItem> items,
            Long version,
            CreditCardId creditCardId
    ) {
        this.id = Objects.requireNonNull(id, "Order id is required");
        this.customerId = Objects.requireNonNull(customerId, "Customer id is required");
        this.totalAmount = Objects.requireNonNull(totalAmount, "Total amount is required");
        this.totalItems = Objects.requireNonNull(totalItems, "Total items are required");
        this.placedAt = placedAt;
        this.paidAt = paidAt;
        this.canceledAt = canceledAt;
        this.readyAt = readyAt;
        this.billing = billing;
        this.shipping = shipping;
        this.status = Objects.requireNonNull(status, "Order status is required");
        this.paymentMethod = paymentMethod;
        this.items = Objects.requireNonNull(items, "Order items are required");
        this.version = version;
        this.creditCardId = creditCardId;
    }

    public static Order draft(CustomerId customerId) {
        return new Order(
                new OrderId(),
                customerId,
                Money.ZERO,
                Quantity.ZERO,
                null,
                null,
                null,
                null,
                null,
                null,
                OrderStatus.DRAFT,
                null,
                new HashSet<>(),
                null,
                null
        );
    }


    public void addItem(Product product, Quantity quantity) {
        Objects.requireNonNull(product, "Product cannot be null");
        Objects.requireNonNull(quantity, "Quantity cannot be null");

        verifyIfChangeable();

        product.checkOutOfStock();

        OrderItem item = OrderItem.brandNew()
                .orderId(this.id())
                .quantity(quantity)
                .product(product)
                .build();

        items.add(item);
        recalculateTotal();
    }

    public void removeItem(OrderItemId orderItemId) {
        verifyIfChangeable();
        Objects.requireNonNull(orderItemId, "Order item id cannot be null");

        OrderItem orderItem = findOrderItem(orderItemId);
        items.remove(orderItem);
        recalculateTotal();
    }

    public void changeItemQuantity(OrderItemId orderItemId, Quantity quantity) {
        Objects.requireNonNull(orderItemId, "Order item id cannot be null");
        Objects.requireNonNull(quantity, "Quantity cannot be null");

        verifyIfChangeable();

        OrderItem orderItem = findOrderItem(orderItemId);
        orderItem.changeQuantity(quantity);
        recalculateTotal();
    }

    public void place() {
        verifyIfCanChangeToPlaced();
        changeStatus(OrderStatus.PLACED);
        placedAt = OffsetDateTime.now();
        publishDomainEvent(new OrderPlacedEvent(id, customerId, placedAt));
    }

    public void markAsPaid() {
        changeStatus(OrderStatus.PAID);
        paidAt = OffsetDateTime.now();
        publishDomainEvent(new OrderPaidEvent(id, customerId, paidAt));
    }

    public void markAsReady() {
        changeStatus(OrderStatus.READY);
        readyAt = OffsetDateTime.now();
        publishDomainEvent(new OrderReadyEvent(id, customerId, readyAt));
    }

    public void cancel() {
        changeStatus(OrderStatus.CANCELED);
        canceledAt = OffsetDateTime.now();
        publishDomainEvent(new OrderCanceledEvent(id, customerId, canceledAt));
    }

    public void changePaymentMethod(PaymentMethod paymentMethod, CreditCardId creditCardId) {
        Objects.requireNonNull(paymentMethod, "Payment method cannot be null");
        if(paymentMethod.equals(PaymentMethod.CREDIT_CARD)) {
            Objects.requireNonNull(creditCardId, "Credit card id cannot be null");
            this.creditCardId = creditCardId;
        }
        verifyIfChangeable();
        this.paymentMethod = paymentMethod;
    }

    public void changeBilling(Billing newBilling) {
        Objects.requireNonNull(newBilling, "Billing info cannot be null");
        verifyIfChangeable();
        this.billing = newBilling;
    }

    public void changeShipping(Shipping newShipping) {
        Objects.requireNonNull(newShipping, "Shipping info cannot be null");

        if(newShipping.expectedDate().isBefore(LocalDate.now())) {
            throw new OrderInvalidShippingDeliveryDateException(id);
        }

        verifyIfChangeable();

        this.shipping = newShipping;
        this.recalculateTotal();
    }

    private void recalculateTotal() {
        BigDecimal totalItemsAmount = items.stream().map(i -> i.totalAmount().value()).reduce(BigDecimal.ZERO, BigDecimal::add);

        Integer totalItemsQuantity = items.stream().map(i -> i.quantity().value()).reduce(0, Integer::sum);

        BigDecimal shippingCost;
        if(this.shipping == null) {
            shippingCost = BigDecimal.ZERO;
        } else {
            shippingCost = this.shipping.cost().value();
        }

        BigDecimal totalAmountWithShippingCost = totalItemsAmount.add(shippingCost);

        this.totalAmount = new Money(totalAmountWithShippingCost);
        this.totalItems = new Quantity(totalItemsQuantity);
    }

    private OrderStatus changeStatus(OrderStatus newOrderStatus) {
        Objects.requireNonNull(newOrderStatus, "Order status cannot be null");
        if(this.status.cannotChangeTo(newOrderStatus)) {
            throw new OrderStatusCannotBeChangedException(this.id, status, newOrderStatus);
        }
        return this.status = newOrderStatus;
    }

    private void verifyIfCanChangeToPlaced() {
        if (this.shipping() == null) {
            throw OrderCannotBePlacedException.noShippingInfo(this.id());
        }
        if (this.billing() == null) {
            throw OrderCannotBePlacedException.noBillingInfo(this.id());
        }
        if (this.paymentMethod() == null) {
            throw OrderCannotBePlacedException.noPaymentMethod(this.id());
        }
        if (this.items() == null || this.items().isEmpty()) {
            throw OrderCannotBePlacedException.noItems(this.id());
        }
    }

    private void verifyIfChangeable() {
        if(!isDraft()) {
            throw new OrderCannotBeEditedException(this.id, this.status);
        }
    }

    private OrderItem findOrderItem(OrderItemId orderItemId) {
        Objects.requireNonNull(orderItemId, "Order item id cannot be null");
        return this.items.stream()
                .filter(i -> i.id().equals(orderItemId))
                .findFirst()
                .orElseThrow(()-> new OrderDoesNotContainOrderItemException(this.id, orderItemId));
    }

    public boolean isDraft() {
        return OrderStatus.DRAFT.equals(status);
    }

    public boolean isPlaced() {
        return OrderStatus.PLACED.equals(status);
    }

    public boolean isPaid() {
        return OrderStatus.PAID.equals(status);
    }

    public boolean isReady() {
        return OrderStatus.READY.equals(status);
    }

    public boolean isCanceled() {
        return OrderStatus.CANCELED.equals(status);
    }

    public OrderId id() {
        return id;
    }

    public CustomerId customerId() {
        return customerId;
    }

    public Money totalAmount() {
        return totalAmount;
    }

    public Quantity totalItems() {
        return totalItems;
    }

    public OffsetDateTime placedAt() {
        return placedAt;
    }

    public OffsetDateTime paidAt() {
        return paidAt;
    }

    public OffsetDateTime canceledAt() {
        return canceledAt;
    }

    public OffsetDateTime readyAt() {
        return readyAt;
    }

    public Billing billing() {
        return billing;
    }

    public Shipping shipping() {
        return shipping;
    }

    public OrderStatus status() {
        return status;
    }

    public PaymentMethod paymentMethod() {
        return paymentMethod;
    }

    public Set<OrderItem> items() {
        return Collections.unmodifiableSet(items);
    }

    public Long version() {
        return version;
    }

    private void setVersion(Long version) {
        this.version = version;
    }

    public CreditCardId creditCardId() {
        return creditCardId;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        Order order = (Order) o;
        return Objects.equals(id, order.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
