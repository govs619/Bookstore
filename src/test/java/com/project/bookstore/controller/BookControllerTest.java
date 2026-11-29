
package com.project.bookstore.controller;

import com.project.bookstore.dto.book.BookResponse;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.service.BookService;
import com.project.bookstore.dto.common.PageResponse;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BookController.class)
@AutoConfigureMockMvc(addFilters = false)
class BookControllerTest {

    private static final String BASE_URL = "/api/v1/books";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookService bookService;

    @Test
    void getAllBooksShouldReturn200AndBookList() throws Exception {

        when(bookService.getAllBooks(any(Pageable.class))).thenReturn(new PageResponse<>(List.of(
                createBookResponse(1L, "Effective Java"),
                createBookResponse(2L, "Clean Code")
        ), 0, 10, 2, 1, true, true));

        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].title").value("Effective Java"))
                .andExpect(jsonPath("$.content[1].title").value("Clean Code"))
                .andExpect(jsonPath("$.totalElements").value(2));

        verify(bookService).getAllBooks(any(Pageable.class));
    }

    @Test
    void getBookByIdShouldReturn200AndBook() throws Exception {

        when(bookService.getBookById(1L))
                .thenReturn(createBookResponse(1L, "Effective Java"));

        mockMvc.perform(get(BASE_URL + "/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Effective Java"))
                .andExpect(jsonPath("$.price").value(650));

        verify(bookService).getBookById(1L);
    }

    @Test
    void createBookShouldReturn201WhenRequestIsValid()
            throws Exception {

        when(bookService.createBook(any()))
                .thenReturn(createBookResponse(1L, "Effective Java"));

        String requestBody = """
                {
                    "title": "Effective Java",
                    "author": "Joshua Bloch",
                    "description": "Java best practices",
                    "price": 650.00,
                    "stock": 10
                }
                """;

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Effective Java"));

        verify(bookService).createBook(any());
    }

    @Test
    void createBookShouldReturn400WhenRequestIsInvalid()
            throws Exception {

        String requestBody = """
                {
                    "title": "",
                    "author": "",
                    "price": -100,
                    "stock": -5
                }
                """;

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.title").exists())
                .andExpect(jsonPath("$.validationErrors.author").exists())
                .andExpect(jsonPath("$.validationErrors.price").exists())
                .andExpect(jsonPath("$.validationErrors.stock").exists());

        verify(bookService, never())
                .createBook(any());
    }

    @Test
    void updateBookShouldReturn200WhenRequestIsValid() throws Exception {

        when(bookService.updateBook(eq(1L), any()))
                .thenReturn(createBookResponse(
                        1L, "Effective Java Updated"
                ));

        String requestBody = """
                {
                    "title": "Effective Java Updated",
                    "author": "Joshua Bloch",
                    "description": "Java best practices",
                    "price": 650.00,
                    "stock": 10
                }
                """;

        mockMvc.perform(put(BASE_URL + "/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title")
                        .value("Effective Java Updated"));

        verify(bookService).updateBook(eq(1L), any());
    }

    @Test
    void getBookByIdShouldReturn404WhenBookDoesNotExist()
            throws Exception {

        when(bookService.getBookById(999L))
                .thenThrow(new ResourceNotFoundException(
                        "Book not found with id: 999"
                ));

        mockMvc.perform(get(BASE_URL + "/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message")
                        .value("Book not found with id: 999"));
    }

    // Test data helper

    private BookResponse createBookResponse(Long id, String title) {

        return new BookResponse(
                id,
                title,
                "Joshua Bloch",
                "Java best practices",
                BigDecimal.valueOf(650),
                10
        );
    }
}
