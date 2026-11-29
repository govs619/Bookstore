
package com.project.bookstore.controller;

import com.project.bookstore.constants.OrderStatus;
import com.project.bookstore.constants.PaymentMethod;
import com.project.bookstore.dto.order.OrderResponse;
import com.project.bookstore.exception.IdempotencyConflictException;
import com.project.bookstore.exception.PaymentFailedException;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.service.OrderService;
import com.project.bookstore.service.model.PlaceOrderResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.project.bookstore.dto.common.PageResponse;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrderController.class)
@WithMockUser(username = "user@example.com", roles = "USER")
class OrderControllerTest {

    private static final String EMAIL = "user@example.com";
    private static final String BASE_URL = "/api/v1/orders";

    private static final String KEY = "550e8400-e29b-41d4-a716-446655440000";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    @Test
    void placeOrderShouldReturn201ForNewVisaOrder() throws Exception {

        OrderResponse response = createOrderResponse(100L, OrderStatus.PLACED);

        when(orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY)).thenReturn(new PlaceOrderResult(response, false));

        mockMvc.perform(post(BASE_URL)
                        .with(csrf())
                        .header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(visaRequest()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.totalAmount").value(1300));

        verify(orderService).placeOrder(EMAIL, PaymentMethod.VISA, KEY);
    }

    @Test
    void placeOrderShouldReturn201ForNewMastercardOrder() throws Exception {

        OrderResponse response = createOrderResponse(101L, OrderStatus.PLACED);

        when(orderService.placeOrder(EMAIL, PaymentMethod.MASTERCARD, KEY)).thenReturn(new PlaceOrderResult(response, false));

        mockMvc.perform(post(BASE_URL)
                        .with(csrf())
                        .header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentMethod\": \"MASTERCARD\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(101));

        verify(orderService).placeOrder(EMAIL, PaymentMethod.MASTERCARD, KEY);
    }

    @Test
    void placeOrderShouldReturn200ForIdempotentReplay() throws Exception {

        OrderResponse response = createOrderResponse(100L, OrderStatus.PLACED);

        when(orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY)).thenReturn(new PlaceOrderResult(response, true));

        mockMvc.perform(post(BASE_URL)
                        .with(csrf())
                        .header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(visaRequest()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.status").value("PLACED"));

        verify(orderService).placeOrder(EMAIL, PaymentMethod.VISA, KEY);
    }

    @Test
    void placeOrderShouldReturn409ForIdempotencyConflict() throws Exception {

        when(orderService.placeOrder(EMAIL, PaymentMethod.MASTERCARD, KEY)).thenThrow(new IdempotencyConflictException("Idempotency key already used with a different payment method"));

        mockMvc.perform(post(BASE_URL)
                        .with(csrf())
                        .header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentMethod\": \"MASTERCARD\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Idempotency key already used with a different payment method"));
    }

    @Test
    void placeOrderShouldReturn400WhenIdempotencyKeyMissing() throws Exception {

        mockMvc.perform(post(BASE_URL)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(visaRequest()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(orderService);
    }

    @Test
    void placeOrderShouldReturn400ForInvalidIdempotencyKey() throws Exception {

        mockMvc.perform(post(BASE_URL)
                        .with(csrf())
                        .header("Idempotency-Key", "invalid-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(visaRequest()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Idempotency key must be a valid UUID"));

        verifyNoInteractions(orderService);
    }

    @Test
    void placeOrderShouldReturn400WhenPaymentMethodMissing() throws Exception {

        mockMvc.perform(post(BASE_URL)
                        .with(csrf())
                        .header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.paymentMethod").exists());

        verifyNoInteractions(orderService);
    }

    @Test
    void placeOrderShouldReturn400ForUnsupportedPaymentMethod() throws Exception {

        mockMvc.perform(post(BASE_URL)
                        .with(csrf())
                        .header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentMethod\": \"AMEX\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(orderService);
    }

    @Test
    void placeOrderShouldReturn402WhenPaymentFails() throws Exception {

        when(orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY)).thenThrow(new PaymentFailedException("Visa payment failed"));

        mockMvc.perform(post(BASE_URL)
                        .with(csrf())
                        .header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(visaRequest()))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value(402))
                .andExpect(jsonPath("$.message").value("Visa payment failed"));
    }

    @Test
    void getMyOrdersShouldReturn200AndOrderList() throws Exception {

        when(orderService.getMyOrders(eq(EMAIL), any(Pageable.class)))
                .thenReturn(new PageResponse<>(List.of(
                        createOrderResponse(100L, OrderStatus.PLACED),
                        createOrderResponse(101L, OrderStatus.CANCELLED)
                ), 1, 2, 5, 3, false, false));

        mockMvc.perform(get(BASE_URL).param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(100))
                .andExpect(jsonPath("$.content[1].status").value("CANCELLED"))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(orderService).getMyOrders(eq(EMAIL), captor.capture());
        assertEquals(1, captor.getValue().getPageNumber());
        assertEquals(2, captor.getValue().getPageSize());
    }

    @Test
    void getOrderByIdShouldReturn200() throws Exception {

        when(orderService.getOrderById(EMAIL, 100L))
                .thenReturn(createOrderResponse(100L, OrderStatus.PLACED));

        mockMvc.perform(get(BASE_URL + "/100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.status").value("PLACED"));

        verify(orderService).getOrderById(EMAIL, 100L);
    }

    @Test
    void getOrderByIdShouldReturn404WhenOrderNotOwned() throws Exception {

        when(orderService.getOrderById(EMAIL, 999L))
                .thenThrow(new ResourceNotFoundException("Order not found with id: 999"));

        mockMvc.perform(get(BASE_URL + "/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Order not found with id: 999"));
    }

    @Test
    void cancelOrderShouldReturn200AndCancelledStatus() throws Exception {

        when(orderService.cancelOrder(EMAIL, 100L))
                .thenReturn(createOrderResponse(100L, OrderStatus.CANCELLED));

        mockMvc.perform(patch(BASE_URL + "/100/cancel")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        verify(orderService).cancelOrder(EMAIL, 100L);
    }

    // ---------------- TEST HELPERS ----------------

    private String visaRequest() {
        return "{\"paymentMethod\": \"VISA\"}";
    }

    private OrderResponse createOrderResponse(Long id, OrderStatus status) {

        return new OrderResponse(
                id,
                LocalDateTime.of(2026, 11, 20, 10, 0),
                status,
                BigDecimal.valueOf(1300),
                List.of()
        );
    }
}
