package com.henio.algashop.billing.infrastructure.persistence.creditcard;

import com.henio.algashop.billing.application.creditcard.query.CreditCardOutput;
import com.henio.algashop.billing.application.creditcard.query.CreditCardQueryService;
import com.henio.algashop.billing.application.utility.Mapper;
import com.henio.algashop.billing.domain.model.creditcard.CreditCardNotFoundException;
import com.henio.algashop.billing.domain.model.creditcard.CreditCardRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CreditCardQueryServiceImpl implements CreditCardQueryService {

    private final CreditCardRepository creditCardRepository;
    private final Mapper mapper;

    @Override
    public CreditCardOutput findOne(UUID customerId, UUID creditCardId) {
        return creditCardRepository.findByCustomerIdAndId(customerId, creditCardId)
                .map(c-> mapper.convert(c, CreditCardOutput.class))
                .orElseThrow(()-> new CreditCardNotFoundException("CreditCard not found"));
    }

    @Override
    public List<CreditCardOutput> findAllByCustomer(UUID customerId) {
        return creditCardRepository.findAllByCustomerId(customerId)
                .stream()
                .map(creditCard -> mapper.convert(creditCard, CreditCardOutput.class))
                .toList();
    }
}
