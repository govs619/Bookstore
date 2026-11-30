package com.project.bookstore.service.impl;

import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.CartEntity;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

@Component
public class CartPricingCalculator {

    public BigDecimal calculateTotalAmount(CartEntity cart, Map<Long, BookEntity> books) {
        throw new UnsupportedOperationException("Not implemented");
    }
}
