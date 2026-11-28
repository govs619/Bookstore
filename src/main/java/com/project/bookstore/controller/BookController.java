package com.project.bookstore.controller;

import com.project.bookstore.dto.book.BookRequest;
import com.project.bookstore.dto.book.BookResponse;
import com.project.bookstore.service.BookService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.project.bookstore.dto.common.PageResponse;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;

import static com.project.bookstore.constants.ApiPaths.BOOKS;
import static com.project.bookstore.constants.PaginationConstants.BOOKS_DEFAULT_PAGE_SIZE;
import static com.project.bookstore.constants.PaginationConstants.BOOKS_DEFAULT_SORT;

@RestController
@RequestMapping(BOOKS)
@RequiredArgsConstructor
@Tag(
        name = "Book Management",
        description = "APIs for creating, retrieving, updating and deleting books"
)
public class BookController {
    private final BookService bookService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse createBook(@Valid @RequestBody BookRequest request) {
        return bookService.createBook(request);
    }

    @GetMapping
    public PageResponse<BookResponse> getAllBooks(
            @ParameterObject @PageableDefault(size = BOOKS_DEFAULT_PAGE_SIZE, sort = BOOKS_DEFAULT_SORT) Pageable pageable) {
        return bookService.getAllBooks(pageable);
    }

    @GetMapping("/{id}")
    public BookResponse getBookById(@PathVariable Long id) {
        return bookService.getBookById(id);
    }

    @GetMapping("/search/title")
    public PageResponse<BookResponse> searchBooksByTitle(
            @RequestParam String title,
            @ParameterObject @PageableDefault(size = BOOKS_DEFAULT_PAGE_SIZE, sort = BOOKS_DEFAULT_SORT) Pageable pageable) {
        return bookService.searchBooksByTitle(title, pageable);
    }

    @GetMapping("/search/author")
    public PageResponse<BookResponse> searchBooksByAuthor(
            @RequestParam String author,
            @ParameterObject @PageableDefault(size = BOOKS_DEFAULT_PAGE_SIZE, sort = BOOKS_DEFAULT_SORT) Pageable pageable) {
        return bookService.searchBooksByAuthor(author, pageable);
    }

    @PutMapping("/{id}")
    public BookResponse updateBook(@PathVariable Long id, @Valid @RequestBody BookRequest request) {
        return bookService.updateBook(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBook(@PathVariable Long id) {
        bookService.deleteBook(id);
    }
}
