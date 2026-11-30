package com.project.bookstore.service.impl;

import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.repository.BookRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookLockServiceTest {

    @Mock
    private BookRepository bookRepository;

    @InjectMocks
    private BookLockService bookLockService;

    @Test
    void lockBooksShouldLockBooksInSortedOrder() {

        BookEntity book1 = createBook(1L);
        BookEntity book2 = createBook(2L);
        BookEntity book3 = createBook(3L);

        when(bookRepository.findAllByIdForUpdate(List.of(1L, 2L, 3L))).thenReturn(List.of(book1, book2, book3));

        Map<Long, BookEntity> result = bookLockService.lockBooks(List.of(3L, 1L, 3L, 2L));

        assertEquals(List.of(1L, 2L, 3L), new ArrayList<>(result.keySet()));
        assertEquals(book1, result.get(1L));
        assertEquals(book2, result.get(2L));
        assertEquals(book3, result.get(3L));

        verify(bookRepository).findAllByIdForUpdate(List.of(1L, 2L, 3L));
    }

    @Test
    void lockBooksShouldReturnEmptyMapForEmptyInput() {

        Map<Long, BookEntity> result = bookLockService.lockBooks(List.of());

        assertTrue(result.isEmpty());

        verifyNoInteractions(bookRepository);
    }

    @Test
    void lockBooksShouldThrowWhenBooksAreMissing() {

        List<Long> bookIds = List.of(1L, 2L);

        when(bookRepository.findAllByIdForUpdate(bookIds)).thenReturn(List.of(createBook(1L)));

        assertThrows(ResourceNotFoundException.class, () -> bookLockService.lockBooks(bookIds));
    }

    private BookEntity createBook(Long id) {

        BookEntity book = new BookEntity();
        book.setId(id);
        book.setTitle("Book " + id);
        book.setPrice(BigDecimal.valueOf(500));
        book.setStock(10);

        return book;
    }
}
