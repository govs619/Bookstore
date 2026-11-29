
package com.project.bookstore.controller;

import com.project.bookstore.dto.cart.AddCartItemRequest;
import com.project.bookstore.dto.cart.CartResponse;
import com.project.bookstore.dto.cart.UpdateCartItemRequest;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.service.CartService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CartController.class)
@WithMockUser(username = "user@example.com", roles = "USER")
class CartControllerTest {

    private static final String EMAIL = "user@example.com";
    private static final String BASE_URL = "/api/v1/cart";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CartService cartService;

    @Test
    void getCartShouldReturn200() throws Exception {

        when(cartService.getCart(EMAIL)).thenReturn(createCartResponse());

        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.totalItems").value(0))
                .andExpect(jsonPath("$.totalAmount").value(0));

        verify(cartService).getCart(EMAIL);
    }

    @Test
    void addItemShouldReturn200() throws Exception {
        when(cartService.addItem(eq(EMAIL), any(AddCartItemRequest.class))).thenReturn(createCartResponse());

        String requestBody = "{\"bookId\": 1, \"quantity\": 2}";

        mockMvc.perform(post(BASE_URL + "/items")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());

        verify(cartService).addItem(EMAIL, new AddCartItemRequest(1L, 2));
    }

    @Test
    void addItemShouldReturn400ForInvalidQuantity() throws Exception {
        String requestBody = "{\"bookId\": 1, \"quantity\": -2}";
        mockMvc.perform(post(BASE_URL + "/items")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(
                        "$.validationErrors.quantity"
                ).exists());

        verify(cartService, never()).addItem(eq(EMAIL), any(AddCartItemRequest.class));
    }

    @Test
    void updateItemShouldReturn200() throws Exception {
        when(cartService.updateItem(eq(EMAIL), eq(1L), any(UpdateCartItemRequest.class))).thenReturn(createCartResponse());

        String requestBody = "{\"quantity\": 5}";

        mockMvc.perform(put(BASE_URL + "/items/1")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());

        verify(cartService).updateItem(EMAIL, 1L, new UpdateCartItemRequest(5));
    }

    @Test
    void removeItemShouldReturn204() throws Exception {
        mockMvc.perform(delete(BASE_URL + "/items/1")
                        .with(csrf()))
                .andExpect(status().isNoContent());

        verify(cartService).removeItem(EMAIL, 1L);
    }

    @Test
    void clearCartShouldReturn204() throws Exception {
        mockMvc.perform(delete(BASE_URL + "/items")
                        .with(csrf()))
                .andExpect(status().isNoContent());

        verify(cartService).clearCart(EMAIL);
    }

    @Test
    void getCartShouldReturn404WhenCartDoesNotExist() throws Exception {
        when(cartService.getCart(EMAIL))
                .thenThrow(new ResourceNotFoundException("Cart not found for authenticated user"));

        mockMvc.perform(get(BASE_URL)
                        .with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Cart not found for authenticated user"));
    }

    private CartResponse createCartResponse() {

        return new CartResponse(
                1L,
                List.of(),
                0,
                BigDecimal.ZERO
        );
    }
}
