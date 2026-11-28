package com.project.bookstore.service;

import com.project.bookstore.dto.cart.AddCartItemRequest;
import com.project.bookstore.dto.cart.CartResponse;
import com.project.bookstore.dto.cart.UpdateCartItemRequest;

public interface CartService {

    CartResponse getCart(String email);

    CartResponse addItem(String email, AddCartItemRequest request);

    CartResponse updateItem(String email, Long bookId, UpdateCartItemRequest request);

    void removeItem(String email, Long bookId);

    void clearCart(String email);
}
