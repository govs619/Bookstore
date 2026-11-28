
package com.project.bookstore.service.impl;

import com.project.bookstore.dto.cart.AddCartItemRequest;
import com.project.bookstore.dto.cart.CartResponse;
import com.project.bookstore.dto.cart.UpdateCartItemRequest;
import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.CartEntity;
import com.project.bookstore.entity.CartItemEntity;
import com.project.bookstore.entity.UserEntity;
import com.project.bookstore.exception.BadRequestException;
import com.project.bookstore.exception.InsufficientStockException;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.mapper.CartMapper;
import com.project.bookstore.repository.BookRepository;
import com.project.bookstore.repository.CartRepository;
import com.project.bookstore.repository.UserRepository;
import com.project.bookstore.service.CartService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CartServiceImpl implements CartService {

    private final CartRepository cartRepository;
    private final BookRepository bookRepository;
    private final UserRepository userRepository;
    private final CartMapper cartMapper;

    @Override
    public CartResponse getCart(String email) {
        log.info("Fetching cart for authenticated user");
        // Read-only: return an empty, unsaved cart if the user has none yet.
        CartEntity cart = cartRepository.findByUserEmail(email)
                .orElseGet(() -> CartEntity.builder().user(findUserByEmail(email)).build());
        log.info("Cart retrieved successfully with id: {}", cart.getId());
        return cartMapper.toResponse(cart);
    }

    @Override
    @Transactional
    public CartResponse addItem(String email, AddCartItemRequest request) {
        log.info("Adding book id: {} to cart", request.bookId());
        BookEntity book = findBookById(request.bookId());
        //  If a user doesn't have a cart, create one automatically when they first add a book.
        CartEntity cart = getOrCreateCart(email);
        
        // If a book already exists in the cart, increase its quantity; otherwise, add the book item to the cart.
        CartItemEntity existingItem = cart.getItems()
                .stream()
                .filter(item -> item.getBook().getId().equals(book.getId()))
                .findFirst()
                .orElse(null);

        
        long newQuantity = request.quantity().longValue();

        if (existingItem != null) {
            //  If the book already exists in the cart, add the requested quantity to the existing quantity.
            newQuantity += existingItem.getQuantity();
        }

        // Validate requested quantities against available stock.
        validateStock(book, newQuantity);
        
        // If a book already exists in the cart, increase its quantity; otherwise, add the book item to the cart.
        if (existingItem != null) {
            existingItem.setQuantity((int) newQuantity);
        } else {
            cart.getItems().add(CartItemEntity.builder()
                    .cart(cart)
                    .book(book)
                    .quantity((int) newQuantity)
                    .build());
        }

        CartEntity savedCart = cartRepository.save(cart);
        log.info("Book id: {} added successfully to cart id: {}", book.getId(), savedCart.getId());
        return cartMapper.toResponse(savedCart);
    }

    @Override
    @Transactional
    public CartResponse updateItem(String email, Long bookId, UpdateCartItemRequest request) {
        log.info("Updating quantity for book id: {}", bookId);
        CartEntity cart = getOrCreateCart(email);
        CartItemEntity cartItem = findCartItem(cart, bookId);

        validateStock(cartItem.getBook(), request.quantity());

        cartItem.setQuantity(request.quantity());

        CartEntity savedCart = cartRepository.save(cart);
        log.info("Updated book id: {} quantity to: {}", bookId, request.quantity());
        return cartMapper.toResponse(savedCart);
    }

    @Override
    @Transactional
    public void removeItem(String email, Long bookId) {
        log.info("Removing book id: {} from cart", bookId);
        CartEntity cart = getOrCreateCart(email);
        CartItemEntity cartItem = findCartItem(cart, bookId);

        cart.getItems().remove(cartItem);
        // Keep both sides of the bidirectional relationship synchronized in memory.
        cartItem.setCart(null);
        log.info("Book id: {} removed from cart id: {}", bookId, cart.getId());
    }

    @Override
    @Transactional
    public void clearCart(String email) {
        log.info("Clearing cart for authenticated user");
        CartEntity cart = getOrCreateCart(email);

        for (CartItemEntity item : cart.getItems()) {
            // Keep both sides of the bidirectional relationship synchronized in memory.
            item.setCart(null);
        }

        cart.getItems().clear();
        log.info("Cart cleared successfully with id: {}", cart.getId());
    }

    private UserEntity findUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private CartEntity getOrCreateCart(String email) {
        return cartRepository.findByUserEmail(email)
                .orElseGet(() -> {
                    UserEntity user = findUserByEmail(email);

                    CartEntity savedCart = cartRepository.save(CartEntity.builder().user(user).build());

                    log.info("Created new cart with id: {}", savedCart.getId());
                    return savedCart;
                });
    }

    private BookEntity findBookById(Long bookId) {
        return bookRepository.findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found with id: " + bookId));
    }

    private CartItemEntity findCartItem(CartEntity cart, Long bookId) {
        return cart.getItems()
                .stream()
                .filter(item -> item.getBook().getId().equals(bookId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Book id: " + bookId + " not found in cart"));
    }

    private void validateStock(BookEntity book, long quantity) {
        if (quantity <= 0) {
            throw new BadRequestException("Quantity must be greater than zero");
        }

        if (quantity > book.getStock()) {
            throw new InsufficientStockException("Insufficient stock for book id: " + book.getId()
                    + ". Available: " + book.getStock()
                    + ", Requested: " + quantity);
        }
    }
}

