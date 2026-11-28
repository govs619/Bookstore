package com.project.bookstore.mapper;

import com.project.bookstore.dto.cart.CartItemResponse;
import com.project.bookstore.dto.cart.CartResponse;
import com.project.bookstore.entity.CartEntity;
import com.project.bookstore.entity.CartItemEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.math.BigDecimal;
import java.util.List;

@Mapper(componentModel = "spring")
public interface CartMapper {

    @Mapping(target = "bookId", source = "book.id")
    @Mapping(target = "bookTitle", source = "book.title")
    @Mapping(target = "unitPrice", source = "book.price")
    @Mapping(target = "subtotal", expression = "java(item.getSubtotal())")
    CartItemResponse toItemResponse(CartItemEntity item);

    List<CartItemResponse> toItemResponses(List<CartItemEntity> items);

    @Mapping(target = "totalItems", expression = "java(calculateTotalItems(cart))")
    @Mapping(target = "totalAmount", expression = "java(calculateTotalAmount(cart))")
    CartResponse toResponse(CartEntity cart);

    default Integer calculateTotalItems(CartEntity cart) {
        return cart.getItems().stream()
                .mapToInt(CartItemEntity::getQuantity)
                .sum();
    }

    default BigDecimal calculateTotalAmount(CartEntity cart) {
        return cart.getItems().stream()
                .map(CartItemEntity::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
