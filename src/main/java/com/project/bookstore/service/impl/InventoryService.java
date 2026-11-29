package com.project.bookstore.service.impl;

import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.CartEntity;
import com.project.bookstore.entity.CartItemEntity;
import com.project.bookstore.entity.OrderEntity;
import com.project.bookstore.entity.OrderItemEntity;
import com.project.bookstore.exception.InsufficientStockException;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.repository.BookRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class InventoryService {

    private final BookRepository bookRepository;

    public Map<Long, BookEntity> lockBooks(List<Long> bookIds) {

        List<Long> uniqueIds = bookIds.stream()
                .distinct()
                .sorted()
                .toList();

        if (uniqueIds.isEmpty()) {
            return Map.of();
        }

        List<BookEntity> lockedBooks = bookRepository.findAllByIdForUpdate(uniqueIds);

        if (lockedBooks.size() != uniqueIds.size()) {
            throw new ResourceNotFoundException("One or more books were not found");
        }

        return lockedBooks.stream()
                .collect(Collectors.toMap(BookEntity::getId, Function.identity(), (first, second) -> first, LinkedHashMap::new));
    }

    public void validateStock(CartEntity cart, Map<Long, BookEntity> books) {
        for (CartItemEntity item : cart.getItems()) {
            BookEntity book = books.get(item.getBook().getId());

            if (book.getStock() < item.getQuantity()) {
                throw new InsufficientStockException("Insufficient stock for book id: " + book.getId() + ". Available: " + book.getStock() + ", Requested: " + item.getQuantity());
            }
        }
    }

    public BigDecimal calculateTotalAmount(CartEntity cart, Map<Long, BookEntity> books) {
        return cart.getItems().stream()
                .map(item -> {
                    BookEntity book = books.get(item.getBook().getId());

                    return book.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public void deductStock(BookEntity book, int quantity) {
        book.setStock(book.getStock() - quantity);
        log.info("Deducted {} units of book id: {}", quantity, book.getId());
    }

    public void restoreStock(OrderEntity order, Map<Long, BookEntity> books) {
        for (OrderItemEntity item : order.getItems()) {
            BookEntity book = books.get(item.getBook().getId());

            book.setStock(book.getStock() + item.getQuantity());
            log.info("Restored {} units of book id: {}", item.getQuantity(), book.getId());
        }
    }
}
