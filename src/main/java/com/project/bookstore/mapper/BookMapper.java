package com.project.bookstore.mapper;

import com.project.bookstore.dto.book.BookResponse;
import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.dto.book.BookRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface BookMapper {
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "cartItems", ignore = true)
    @Mapping(target = "orderItems", ignore = true)
    BookEntity toEntity(BookRequest request);

    BookResponse toResponse(BookEntity entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "cartItems", ignore = true)
    @Mapping(target = "orderItems", ignore = true)
    void updateEntity(BookRequest request, @MappingTarget BookEntity entity);
}
