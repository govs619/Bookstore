
package com.project.bookstore.service.impl;

import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.CartEntity;
import com.project.bookstore.entity.CartItemEntity;
import com.project.bookstore.entity.OrderEntity;
import com.project.bookstore.entity.OrderItemEntity;
import com.project.bookstore.exception.InsufficientStockException;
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
class InventoryServiceTest {

    @Mock
    private BookRepository bookRepository;

    @InjectMocks
    private InventoryService inventoryService;

    // ---------------- BOOK LOCKING ----------------

    @Test
    void lockBooksShouldLockBooksInSortedOrder() {

        BookEntity book1 = createBook(1L, 10, 500);
        BookEntity book2 = createBook(2L, 5, 700);
        BookEntity book3 = createBook(3L, 8, 900);

        when(bookRepository.findAllByIdForUpdate(List.of(1L, 2L, 3L))).thenReturn(List.of(book1, book2, book3));

        Map<Long, BookEntity> result = inventoryService.lockBooks(List.of(3L, 1L, 3L, 2L));

        assertEquals(3, result.size());

        assertEquals(List.of(1L, 2L, 3L), new ArrayList<>(result.keySet()));

        assertEquals(book1, result.get(1L));
        assertEquals(book2, result.get(2L));
        assertEquals(book3, result.get(3L));

        verify(bookRepository).findAllByIdForUpdate(List.of(1L, 2L, 3L));
    }

    @Test
    void lockBooksShouldReturnEmptyMapForEmptyInput() {

        Map<Long, BookEntity> result = inventoryService.lockBooks(List.of());

        assertTrue(result.isEmpty());

        verifyNoInteractions(bookRepository);
    }

    @Test
    void lockBooksShouldThrowWhenBooksAreMissing() {

        BookEntity book = createBook(1L, 10, 500);

        List<Long> bookIds = List.of(1L, 2L);

        when(bookRepository.findAllByIdForUpdate(bookIds))
                .thenReturn(List.of(book));

        assertThrows(ResourceNotFoundException.class, () -> inventoryService.lockBooks(bookIds));
    }

    // ---------------- STOCK VALIDATION ----------------

    @Test
    void validateStockShouldPassWhenStockIsAvailable() {

        BookEntity book = createBook(1L, 10, 650);

        CartEntity cart = createCart(book, 3);

        Map<Long, BookEntity> books = Map.of(1L, book);

        inventoryService.validateStock(cart, books);

        assertEquals(10, book.getStock());

        verifyNoInteractions(bookRepository);
    }

    @Test
    void validateStockShouldAllowExactAvailableQuantity() {

        BookEntity book = createBook(1L, 5, 650);

        CartEntity cart = createCart(book, 5);

        inventoryService.validateStock(cart, Map.of(1L, book));

        assertEquals(5, book.getStock());
    }

    @Test
    void validateStockShouldThrowWhenStockIsInsufficient() {

        BookEntity book = createBook(1L, 2, 650);

        CartEntity cart = createCart(book, 5);

        Map<Long, BookEntity> books = Map.of(1L, book);

        assertThrows(InsufficientStockException.class, () -> inventoryService.validateStock(cart, books));

        assertEquals(2, book.getStock());
    }

    // ---------------- TOTAL CALCULATION ----------------

    @Test
    void calculateTotalAmountShouldCalculateMultipleBooks() {

        BookEntity book1 = createBook(1L, 10, 500);
        BookEntity book2 = createBook(2L, 10, 700);

        CartEntity cart = new CartEntity();

        CartItemEntity item1 = createCartItem(cart, book1, 2);

        CartItemEntity item2 = createCartItem(cart, book2, 3);

        cart.setItems(new ArrayList<>(List.of(item1, item2)));

        Map<Long, BookEntity> books = Map.of(1L, book1, 2L, book2);

        BigDecimal total = inventoryService.calculateTotalAmount(cart, books);

        // (500 * 2) + (700 * 3) = 3100
        assertEquals(0, BigDecimal.valueOf(3100).compareTo(total));
    }

    @Test
    void calculateTotalAmountShouldReturnZeroForEmptyCart() {

        CartEntity cart = new CartEntity();
        cart.setItems(new ArrayList<>());

        BigDecimal total = inventoryService.calculateTotalAmount(cart, Map.of());

        assertEquals(0, BigDecimal.ZERO.compareTo(total));
    }

    // ---------------- STOCK DEDUCTION ----------------

    @Test
    void deductStockShouldDecreaseAvailableStock() {

        BookEntity book = createBook(1L, 10, 650);

        inventoryService.deductStock(book, 3);

        assertEquals(7, book.getStock());

        verifyNoInteractions(bookRepository);
    }

    @Test
    void deductStockShouldAllowStockToReachZero() {

        BookEntity book = createBook(1L, 5, 650);

        inventoryService.deductStock(book, 5);

        assertEquals(0, book.getStock());
    }

    // ---------------- STOCK RESTORATION ----------------

    @Test
    void restoreStockShouldRestoreCancelledOrderInventory() {

        BookEntity book = createBook(1L, 5, 650);

        OrderEntity order = new OrderEntity();

        OrderItemEntity orderItem = createOrderItem(order, book, 3);

        order.setItems(new ArrayList<>(List.of(orderItem)));

        inventoryService.restoreStock(order, Map.of(1L, book));

        assertEquals(8, book.getStock());
    }

    @Test
    void restoreStockShouldRestoreMultipleBooks() {

        BookEntity book1 = createBook(1L, 5, 500);
        BookEntity book2 = createBook(2L, 3, 700);

        OrderEntity order = new OrderEntity();

        OrderItemEntity item1 = createOrderItem(order, book1, 2);

        OrderItemEntity item2 = createOrderItem(order, book2, 4);

        order.setItems(new ArrayList<>(List.of(item1, item2)));

        inventoryService.restoreStock(order, Map.of(1L, book1, 2L, book2));

        assertEquals(7, book1.getStock());
        assertEquals(7, book2.getStock());
    }

    // ---------------- TEST HELPERS ----------------

    private BookEntity createBook(Long id, int stock, int price) {

        BookEntity book = new BookEntity();
        book.setId(id);
        book.setTitle("Book " + id);
        book.setPrice(BigDecimal.valueOf(price));
        book.setStock(stock);

        return book;
    }

    private CartEntity createCart(BookEntity book, int quantity) {

        CartEntity cart = new CartEntity();

        CartItemEntity item = createCartItem(cart, book, quantity);

        cart.setItems(new ArrayList<>(List.of(item)));

        return cart;
    }

    private CartItemEntity createCartItem(CartEntity cart, BookEntity book, int quantity) {

        return CartItemEntity.builder()
                .cart(cart)
                .book(book)
                .quantity(quantity)
                .build();
    }

    private OrderItemEntity createOrderItem(OrderEntity order, BookEntity book, int quantity) {

        return OrderItemEntity.builder()
                .order(order)
                .book(book)
                .quantity(quantity)
                .unitPrice(book.getPrice())
                .build();
    }
}
