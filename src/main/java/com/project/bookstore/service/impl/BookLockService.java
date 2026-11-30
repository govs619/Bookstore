package com.project.bookstore.service.impl;

import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.repository.BookRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BookLockService {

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
}
