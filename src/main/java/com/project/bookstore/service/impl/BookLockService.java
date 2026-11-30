package com.project.bookstore.service.impl;

import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.repository.BookRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BookLockService {

    private final BookRepository bookRepository;

    public Map<Long, BookEntity> lockBooks(List<Long> bookIds) {
        throw new UnsupportedOperationException("Not implemented");
    }
}
