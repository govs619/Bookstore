package com.project.bookstore.service;

import com.project.bookstore.dto.book.BookRequest;
import com.project.bookstore.dto.book.BookResponse;

import com.project.bookstore.dto.common.PageResponse;
import org.springframework.data.domain.Pageable;

public interface BookService {
    BookResponse createBook(BookRequest request);

    PageResponse<BookResponse> getAllBooks(Pageable pageable);

    BookResponse getBookById(Long id);

    PageResponse<BookResponse> searchBooksByTitle(String title, Pageable pageable);

    PageResponse<BookResponse> searchBooksByAuthor(String author, Pageable pageable);

    BookResponse updateBook(Long id, BookRequest request);

    void deleteBook(Long id);
}
