
package com.project.bookstore.service.impl;

import com.project.bookstore.dto.book.BookRequest;
import com.project.bookstore.dto.book.BookResponse;
import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.exception.DuplicateResourceException;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.mapper.BookMapper;
import com.project.bookstore.repository.BookRepository;
import com.project.bookstore.dto.common.PageResponse;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookServiceImplTest {

    @Mock
    private BookRepository bookRepository;

    @Mock
    private BookMapper bookMapper;

    @InjectMocks
    private BookServiceImpl bookService;

    @Test
    void createBookShouldSaveAndReturnBook() {
        BookRequest request = new BookRequest("Effective Java", "Joshua Bloch", null, BigDecimal.TEN, 5);
        BookEntity entity = new BookEntity();

        BookResponse response = new BookResponse(1L, "Effective Java", null, null, null, null);

        when(bookMapper.toEntity(request)).thenReturn(entity);
        when(bookRepository.save(entity)).thenReturn(entity);
        when(bookMapper.toResponse(entity)).thenReturn(response);

        BookResponse result = bookService.createBook(request);

        assertEquals(1L, result.id());
        assertEquals("Effective Java", result.title());

        verify(bookRepository).save(entity);
    }

    @Test
    void getAllBooksShouldReturnBookList() {
        BookEntity book = new BookEntity();

        BookResponse response = new BookResponse(1L, "Clean Code", null, null, null, null);

        Pageable pageable = PageRequest.of(0, 10);

        when(bookRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(book), pageable, 1));
        when(bookMapper.toResponse(book)).thenReturn(response);

        PageResponse<BookResponse> result = bookService.getAllBooks(pageable);

        assertEquals(1, result.content().size());
        assertEquals("Clean Code", result.content().get(0).title());
        assertEquals(1, result.totalElements());
        assertEquals(1, result.totalPages());

        verify(bookRepository).findAll(pageable);
    }

    @Test
    void getBookByIdShouldReturnBook() {
        BookEntity book = new BookEntity();

        BookResponse response = new BookResponse(1L, "Effective Java", null, null, null, null);

        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));

        when(bookMapper.toResponse(book)).thenReturn(response);

        BookResponse result = bookService.getBookById(1L);

        assertEquals(1L, result.id());
        assertEquals("Effective Java", result.title());
    }

    @Test
    void getBookByIdShouldThrowExceptionWhenNotFound() {
        when(bookRepository.findById(99L)).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class, () -> bookService.getBookById(99L));

        assertEquals("Book not found with id: 99", exception.getMessage());

        verifyNoInteractions(bookMapper);
    }


    @Test
    void updateBookShouldUpdateExistingBook() {
        Long bookId = 1L;

        BookRequest request = new BookRequest(
                "Effective Java Updated",
                "Joshua Bloch",
                "Java best practices",
                BigDecimal.valueOf(700),
                10
        );

        BookEntity existingBook = new BookEntity();
        existingBook.setId(bookId);
        existingBook.setTitle("Effective Java");

        BookResponse response = new BookResponse(
                bookId,
                "Effective Java Updated",
                "Joshua Bloch",
                "Java best practices",
                BigDecimal.valueOf(700),
                10
        );

        when(bookRepository.findById(bookId)).thenReturn(Optional.of(existingBook));

        when(bookMapper.toResponse(existingBook)).thenReturn(response);

        BookResponse result = bookService.updateBook(bookId, request);

        assertEquals(bookId, result.id());
        assertEquals("Effective Java Updated", result.title());
        assertEquals(0, result.price()
                .compareTo(BigDecimal.valueOf(700)));

        verify(bookRepository).existsByTitleIgnoreCaseAndAuthorIgnoreCaseAndIdNot(request.title(), request.author(), bookId);

        verify(bookMapper).updateEntity(request, existingBook);

        verify(bookRepository, never()).save(any(BookEntity.class));
    }
    
    @Test
    void createBookShouldRejectDuplicateRegardlessOfCase() {
        BookRequest request = new BookRequest(
                "effective java",
                "joshua bloch",
                "Java best practices",
                BigDecimal.valueOf(650),
                10
        );

        when(bookRepository.existsByTitleIgnoreCaseAndAuthorIgnoreCase(request.title(), request.author())).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> bookService.createBook(request));

        verify(bookRepository, never()).save(any(BookEntity.class));
    }

    @Test
    void deleteBookShouldDeleteExistingBook() {
        BookEntity book = new BookEntity();
        book.setId(1L);

        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));

        bookService.deleteBook(1L);

        verify(bookRepository).delete(book);
    }

    @Test
    void deleteBookShouldThrowExceptionWhenNotFound() {
        when(bookRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> bookService.deleteBook(99L));

        verify(bookRepository, never()).delete(any(BookEntity.class));
    }
}
