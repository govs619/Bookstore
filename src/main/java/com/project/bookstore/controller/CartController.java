
package com.project.bookstore.controller;

import com.project.bookstore.dto.cart.AddCartItemRequest;
import com.project.bookstore.dto.cart.CartResponse;
import com.project.bookstore.dto.cart.UpdateCartItemRequest;
import com.project.bookstore.service.CartService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import static com.project.bookstore.constants.ApiPaths.CART;

@RestController
@RequestMapping(CART)
@RequiredArgsConstructor
@Slf4j
@Tag(
        name = "Cart Management",
        description = "APIs for viewing and modifying the shopping cart"
)
public class CartController {   

    private final CartService cartService;

    @GetMapping
    public CartResponse getCart(@AuthenticationPrincipal UserDetails userDetails) {
        log.info("Received request to retrieve cart");
        return cartService.getCart(userDetails.getUsername());
    }

    @PostMapping("/items")
    public CartResponse addItem(@AuthenticationPrincipal UserDetails userDetails, @Valid @RequestBody AddCartItemRequest request) {
        log.info("Received request to add book id: {} to cart", request.bookId());
        return cartService.addItem(userDetails.getUsername(), request);
    }

    @PutMapping("/items/{bookId}")
    public CartResponse updateItem(@AuthenticationPrincipal UserDetails userDetails, @PathVariable Long bookId,
                                   @Valid @RequestBody UpdateCartItemRequest request) {
        log.info("Received request to update book id: {} quantity", bookId);
        return cartService.updateItem(userDetails.getUsername(), bookId, request);
    }

    @DeleteMapping("/items/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeItem(@AuthenticationPrincipal UserDetails userDetails, @PathVariable Long bookId) {
        log.info("Received request to remove book id: {} from cart", bookId);
        cartService.removeItem(userDetails.getUsername(), bookId);
    }

    @DeleteMapping("/items")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearCart(@AuthenticationPrincipal UserDetails userDetails) {
        log.info("Received request to clear cart");
        cartService.clearCart(userDetails.getUsername());
    }
}
