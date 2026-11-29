
package com.project.bookstore.service.impl;

import com.project.bookstore.dto.cart.AddCartItemRequest;
import com.project.bookstore.dto.cart.CartResponse;
import com.project.bookstore.dto.cart.UpdateCartItemRequest;
import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.CartEntity;
import com.project.bookstore.entity.CartItemEntity;
import com.project.bookstore.entity.UserEntity;
import com.project.bookstore.exception.InsufficientStockException;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.mapper.CartMapper;
import com.project.bookstore.repository.BookRepository;
import com.project.bookstore.repository.CartRepository;
import com.project.bookstore.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceImplTest {

    private static final String EMAIL = "user@example.com";

    @Mock
    private CartRepository cartRepository;

    @Mock
    private BookRepository bookRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CartMapper cartMapper;

    @InjectMocks
    private CartServiceImpl cartService;

    @Test
    void getCartShouldReturnExistingCart() {
        CartEntity cart = createCart();
        CartResponse response = new CartResponse(1L, List.of(), 0, BigDecimal.ZERO);

        when(cartRepository.findByUserEmail(EMAIL)).thenReturn(Optional.of(cart));

        when(cartMapper.toResponse(cart)).thenReturn(response);

        CartResponse result = cartService.getCart(EMAIL);

        assertEquals(1L, result.id());
        verify(cartRepository).findByUserEmail(EMAIL);
    }

    @Test
    void addItemShouldAddNewBookToCart() {
        CartEntity cart = createCart();
        BookEntity book = createBook(10);

        AddCartItemRequest request = new AddCartItemRequest(1L, 2);

        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));

        when(cartRepository.findByUserEmail(EMAIL)).thenReturn(Optional.of(cart));

        when(cartRepository.save(cart)).thenReturn(cart);

        cartService.addItem(EMAIL, request);

        assertEquals(1, cart.getItems().size());

        CartItemEntity item = cart.getItems().get(0);

        assertEquals(2, item.getQuantity());
        assertSame(book, item.getBook());
        assertSame(cart, item.getCart());

        verify(cartRepository).save(cart);
    }

    @Test
    void addItemShouldIncreaseQuantityWhenBookAlreadyExists() {
        CartEntity cart = createCart();
        BookEntity book = createBook(10);

        CartItemEntity item = createCartItem(cart, book, 2);
        cart.getItems().add(item);

        AddCartItemRequest request = new AddCartItemRequest(1L, 3);

        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));

        when(cartRepository.findByUserEmail(EMAIL)).thenReturn(Optional.of(cart));

        when(cartRepository.save(cart)).thenReturn(cart);

        cartService.addItem(EMAIL, request);

        assertEquals(5, item.getQuantity());
        assertEquals(1, cart.getItems().size());

        verify(cartRepository).save(cart);
    }

    @Test
    void addItemShouldThrowExceptionWhenStockIsInsufficient() {
        CartEntity cart = createCart();
        BookEntity book = createBook(2);

        AddCartItemRequest request = new AddCartItemRequest(1L, 5);

        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));

        when(cartRepository.findByUserEmail(EMAIL)).thenReturn(Optional.of(cart));

        assertThrows(InsufficientStockException.class, () -> cartService.addItem(EMAIL, request));

        assertTrue(cart.getItems().isEmpty());

        verify(cartRepository, never()).save(cart);
        verifyNoInteractions(cartMapper);
    }

    @Test
    void updateItemShouldUpdateQuantity() {
        CartEntity cart = createCart();
        BookEntity book = createBook(10);

        CartItemEntity item = createCartItem(cart, book, 2);
        cart.getItems().add(item);

        UpdateCartItemRequest request = new UpdateCartItemRequest(5);

        when(cartRepository.findByUserEmail(EMAIL)).thenReturn(Optional.of(cart));

        when(cartRepository.save(cart)).thenReturn(cart);

        cartService.updateItem(EMAIL, 1L, request);

        assertEquals(5, item.getQuantity());
        verify(cartRepository).save(cart);
    }

    @Test
    void removeItemShouldRemoveBookFromCart() {
        CartEntity cart = createCart();
        BookEntity book = createBook(10);

        CartItemEntity item = createCartItem(cart, book, 2);
        cart.getItems().add(item);

        when(cartRepository.findByUserEmail(EMAIL)).thenReturn(Optional.of(cart));

        cartService.removeItem(EMAIL, 1L);

        assertTrue(cart.getItems().isEmpty());
        assertNull(item.getCart());

        verify(cartRepository, never()).save(cart);
    }

    @Test
    void clearCartShouldRemoveAllItems() {
        CartEntity cart = createCart();

        BookEntity book1 = createBook(10);

        BookEntity book2 = new BookEntity();
        book2.setId(2L);
        book2.setStock(5);

        CartItemEntity item1 = createCartItem(cart, book1, 2);
        CartItemEntity item2 = createCartItem(cart, book2, 1);

        cart.getItems().add(item1);
        cart.getItems().add(item2);

        when(cartRepository.findByUserEmail(EMAIL)).thenReturn(Optional.of(cart));

        cartService.clearCart(EMAIL);

        assertTrue(cart.getItems().isEmpty());
        assertNull(item1.getCart());
        assertNull(item2.getCart());

        verify(cartRepository, never()).save(cart);
    }

    @Test
    void getCartShouldReturnEmptyCartWithoutSavingWhenCartDoesNotExist() {
        UserEntity user = new UserEntity();
        CartResponse response = new CartResponse(null, List.of(), 0, BigDecimal.ZERO);

        when(cartRepository.findByUserEmail(EMAIL)).thenReturn(Optional.empty());
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartMapper.toResponse(any(CartEntity.class))).thenReturn(response);

        CartResponse result = cartService.getCart(EMAIL);

        assertSame(response, result);
        verify(cartRepository, never()).save(any());
    }

    @Test
    void getCartShouldThrowExceptionWhenUserDoesNotExist() {
        when(cartRepository.findByUserEmail(EMAIL)).thenReturn(Optional.empty());
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class, () -> cartService.getCart(EMAIL));

        assertFalse(exception.getMessage().isBlank());
        verifyNoInteractions(cartMapper);
    }

    @Test
    void addItemShouldCreateCartWhenUserHasNoCart() {
        UserEntity user = new UserEntity();
        BookEntity book = createBook(10);

        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));
        when(cartRepository.findByUserEmail(EMAIL)).thenReturn(Optional.empty());
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartRepository.save(any(CartEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        cartService.addItem(EMAIL, new AddCartItemRequest(1L, 2));

        ArgumentCaptor<CartEntity> captor = ArgumentCaptor.forClass(CartEntity.class);
        verify(cartRepository, times(2)).save(captor.capture());
        CartEntity saved = captor.getAllValues().get(1);
        assertSame(user, saved.getUser());
        assertEquals(1, saved.getItems().size());
    }

    @Test
    void updateItemShouldCreateCartAndThrowWhenBookNotInNewCart() {
        UserEntity user = new UserEntity();

        when(cartRepository.findByUserEmail(EMAIL)).thenReturn(Optional.empty());
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartRepository.save(any(CartEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UpdateCartItemRequest request = new UpdateCartItemRequest(3);

        assertThrows(ResourceNotFoundException.class,
                () -> cartService.updateItem(EMAIL, 1L, request));

        verify(cartRepository).save(any(CartEntity.class));
    }

    @Test
    void removeItemShouldCreateCartAndThrowWhenBookNotInNewCart() {
        UserEntity user = new UserEntity();

        when(cartRepository.findByUserEmail(EMAIL)).thenReturn(Optional.empty());
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartRepository.save(any(CartEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThrows(ResourceNotFoundException.class, () -> cartService.removeItem(EMAIL, 1L));
    }

    @Test
    void clearCartShouldCreateCartAndSucceedWhenUserHasNoCart() {
        UserEntity user = new UserEntity();

        when(cartRepository.findByUserEmail(EMAIL)).thenReturn(Optional.empty());
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(cartRepository.save(any(CartEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        cartService.clearCart(EMAIL);

        verify(cartRepository).save(any(CartEntity.class));
    }

    // Test data helper methods

    private CartEntity createCart() {

        return CartEntity.builder().id(1L).build();
    }

    private BookEntity createBook(int stock) {
        BookEntity book = new BookEntity();
        book.setId(1L);
        book.setTitle("Effective Java");
        book.setStock(stock);

        return book;
    }

    private CartItemEntity createCartItem(CartEntity cart, BookEntity book, int quantity) {
        return CartItemEntity.builder()
                .id(1L)
                .cart(cart)
                .book(book)
                .quantity(quantity)
                .build();
    }
}
