package com.project.bookstore.service.impl;

import com.project.bookstore.dto.book.BookRequest;
import com.project.bookstore.dto.book.BookResponse;
import com.project.bookstore.dto.common.PageResponse;
import com.project.bookstore.entity.BookEntity;
import org.springframework.data.domain.Pageable;
import com.project.bookstore.exception.DuplicateResourceException;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.mapper.BookMapper;
import com.project.bookstore.repository.BookRepository;
import com.project.bookstore.service.BookService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookServiceImpl implements BookService {

    private final BookRepository bookRepository;
    private final BookMapper bookMapper;


    @Override
    @Transactional
    public BookResponse createBook(BookRequest request) {
        log.info("Creating book with title: {}, author: {}", request.title(), request.author());

        if (bookRepository.existsByTitleIgnoreCaseAndAuthorIgnoreCase(request.title(), request.author())) {
            throw new DuplicateResourceException("Book already exists with title: " + request.title() + " and author: " + request.author());
        }

        BookEntity book = bookMapper.toEntity(request);
        BookEntity savedBook = bookRepository.save(book);

        log.info("Book created successfully with id: {}", savedBook.getId());
        return bookMapper.toResponse(savedBook);
    }

    @Override
    public PageResponse<BookResponse> getAllBooks(Pageable pageable) {
        log.info("Fetching books page: {}", pageable);
        PageResponse<BookResponse> books = PageResponse.from(bookRepository.findAll(pageable), bookMapper::toResponse);
        log.info("Successfully fetched {} books", books.content().size());
        return books;
    }

    @Override
    public BookResponse getBookById(Long id) {
        log.info("Fetching book with id: {}", id);
        BookEntity book = findBookById(id);
        return bookMapper.toResponse(book);
    }

    @Override
    public PageResponse<BookResponse> searchBooksByTitle(String title, Pageable pageable) {
        log.info("Searching books by title: {}", title);
        PageResponse<BookResponse> books = PageResponse.from(
                bookRepository.findByTitleContainingIgnoreCase(title, pageable), bookMapper::toResponse);
        log.info("Found {} books matching title: {}", books.totalElements(), title);
        return books;
    }

    @Override
    public PageResponse<BookResponse> searchBooksByAuthor(String author, Pageable pageable) {
        log.info("Searching books by author: {}", author);
        PageResponse<BookResponse> books = PageResponse.from(
                bookRepository.findByAuthorContainingIgnoreCase(author, pageable), bookMapper::toResponse);
        log.info("Found {} books matching author: {}", books.totalElements(), author);
        return books;
    }

    @Override
    @Transactional
    public BookResponse updateBook(Long id, BookRequest request) {
        log.info("Updating book with id: {}", id);

        BookEntity existingBook = findBookById(id);

        if (bookRepository.existsByTitleIgnoreCaseAndAuthorIgnoreCaseAndIdNot(request.title(), request.author(), id)) {
            throw new DuplicateResourceException("Another book already exists with title: " + request.title() + " and author: " + request.author());
        }

        bookMapper.updateEntity(request, existingBook);
        log.info("Book updated successfully with id: {}", id);
        return bookMapper.toResponse(existingBook);
    }

    @Override
    @Transactional
    public void deleteBook(Long id) {
        log.info("Deleting book with id: {}", id);
        BookEntity book = findBookById(id);
        bookRepository.delete(book);
        log.info("Book deleted successfully with id: {}", id);
    }

    private BookEntity findBookById(Long id) {
        return bookRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Book not found with id: " + id));
    }
}