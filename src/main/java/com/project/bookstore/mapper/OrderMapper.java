
package com.project.bookstore.mapper;

import com.project.bookstore.dto.order.OrderItemResponse;
import com.project.bookstore.dto.order.OrderResponse;
import com.project.bookstore.entity.OrderEntity;
import com.project.bookstore.entity.OrderItemEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface OrderMapper {

    @Mapping(target = "bookId", source = "book.id")
    @Mapping(target = "bookTitle", source = "book.title")
    @Mapping(target = "subtotal", expression = "java(item.getSubtotal())")
    OrderItemResponse toItemResponse(OrderItemEntity item);

    List<OrderItemResponse> toItemResponses(List<OrderItemEntity> items);

    OrderResponse toResponse(OrderEntity order);

    List<OrderResponse> toResponses(List<OrderEntity> orders);
}
