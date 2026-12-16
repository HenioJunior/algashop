package com.henio.algashop.ordering.domain.model.order;

import com.henio.algashop.ordering.domain.model.shared.IdGenerator;

import java.util.Objects;
import java.util.UUID;

public record CreditCardId(UUID id) {

    public CreditCardId() {
        this(IdGenerator.generateTimeBasedUUID());
    }

    public CreditCardId {
        Objects.requireNonNull(id);
    }
}
