package com.project.bookstore.service.impl;

import com.project.bookstore.constants.OrderStatus;
import com.project.bookstore.constants.PaymentMethod;
import com.project.bookstore.dto.order.OrderResponse;
import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.CartEntity;
import com.project.bookstore.entity.CartItemEntity;
import com.project.bookstore.entity.OrderEntity;
import com.project.bookstore.entity.OrderItemEntity;
import com.project.bookstore.entity.UserEntity;
import com.project.bookstore.exception.BadRequestException;
import com.project.bookstore.exception.IdempotencyConflictException;
import com.project.bookstore.exception.InsufficientStockException;
import com.project.bookstore.exception.PaymentFailedException;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.dto.common.PageResponse;
import com.project.bookstore.mapper.OrderMapper;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import com.project.bookstore.payment.PaymentGateway;
import com.project.bookstore.payment.PaymentGatewayFactory;
import com.project.bookstore.payment.PaymentResult;
import com.project.bookstore.repository.CartRepository;
import com.project.bookstore.repository.OrderRepository;
import com.project.bookstore.service.model.PlaceOrderResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    private static final String EMAIL = "user@example.com";
    private static final String OTHER_EMAIL = "other@example.com";

    private static final String KEY = "550e8400-e29b-41d4-a716-446655440000";

    private static final BigDecimal PRICE = BigDecimal.valueOf(650);

    private static final BigDecimal TOTAL = BigDecimal.valueOf(1300);

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private CartRepository cartRepository;

    @Mock
    private OrderMapper orderMapper;

    @Mock
    private PaymentGatewayFactory paymentGatewayFactory;

    @Mock
    private PaymentGateway paymentGateway;

    @Mock
    private BookLockService bookLockService;

    @Mock
    private StockValidator stockValidator;

    @Mock
    private CartPricingCalculator pricingCalculator;

    @Mock
    private StockAdjuster stockAdjuster;

    private OrderServiceImpl orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderServiceImpl(
                orderRepository,
                cartRepository,
                orderMapper,
                bookLockService,
                stockValidator,
                pricingCalculator,
                stockAdjuster,
                new OrderFactory("Asia/Kolkata"),
                new OrderPaymentProcessor(paymentGatewayFactory),
                new OrderIdempotencyService(orderRepository, orderMapper));
    }

    // ---------------- PLACE ORDER ----------------

    @Test
    void placeOrderShouldCreateOrderSuccessfully() {

        BookEntity book = createBook(1L, 10);
        CartEntity cart = createCart(book, 2);
        Map<Long, BookEntity> books = Map.of(1L, book);

        mockCheckout(cart, books, PaymentMethod.VISA);

        when(orderRepository.save(any(OrderEntity.class))).thenAnswer(invocation -> {
            OrderEntity order = invocation.getArgument(0);
            order.setId(100L);
            return order;
        });

        when(orderMapper.toResponse(any(OrderEntity.class))).thenReturn(createOrderResponse(100L, OrderStatus.PLACED));

        PlaceOrderResult result = orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY);

        assertFalse(result.replayed());
        assertEquals(100L, result.order().id());

        ArgumentCaptor<OrderEntity> captor = ArgumentCaptor.forClass(OrderEntity.class);

        verify(orderRepository).save(captor.capture());

        OrderEntity savedOrder = captor.getValue();

        assertEquals(KEY, savedOrder.getIdempotencyKey());
        assertEquals(PaymentMethod.VISA, savedOrder.getPaymentMethod());
        assertEquals("TXN-123", savedOrder.getPaymentTransactionId());
        assertEquals(OrderStatus.PLACED, savedOrder.getStatus());
        assertEquals(0, TOTAL.compareTo(savedOrder.getTotalAmount()));

        assertEquals(1, savedOrder.getItems().size());

        OrderItemEntity orderItem = savedOrder.getItems().get(0);

        assertEquals(book, orderItem.getBook());
        assertEquals(savedOrder, orderItem.getOrder());
        assertEquals(2, orderItem.getQuantity());
        assertEquals(0, PRICE.compareTo(orderItem.getUnitPrice()));

        verify(bookLockService).lockBooks(List.of(1L));
        verify(stockValidator).validateStock(cart, books);
        verify(pricingCalculator).calculateTotalAmount(cart, books);
        verify(stockAdjuster).deductStock(savedOrder, books);

        verify(paymentGateway).pay(TOTAL);

        assertTrue(cart.getItems().isEmpty());
        assertNull(orderItem.getId());
    }

    @Test
    void placeOrderShouldClearCartAfterSuccess() {

        BookEntity book = createBook(1L, 10);
        CartEntity cart = createCart(book, 2);
        CartItemEntity cartItem = cart.getItems().get(0);

        mockCheckout(cart, Map.of(1L, book), PaymentMethod.VISA);

        when(orderRepository.save(any(OrderEntity.class))).thenAnswer(invocation -> {
            OrderEntity order = invocation.getArgument(0);
            order.setId(100L);
            return order;
        });

        orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY);

        assertTrue(cart.getItems().isEmpty());
        assertNull(cartItem.getCart());

        verify(orderRepository).save(any(OrderEntity.class));
    }

    // ---------------- IDEMPOTENCY ----------------

    @Test
    void placeOrderShouldReplayExistingOrder() {

        OrderEntity order = createOrder(100L, EMAIL);
        order.setIdempotencyKey(KEY);
        order.setPaymentMethod(PaymentMethod.VISA);

        when(orderRepository.findByUserEmailAndIdempotencyKey(EMAIL, KEY)).thenReturn(Optional.of(order));

        when(orderMapper.toResponse(order)).thenReturn(createOrderResponse(100L, OrderStatus.PLACED));

        PlaceOrderResult result = orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY);

        assertTrue(result.replayed());
        assertEquals(100L, result.order().id());

        verifyNoInteractions(cartRepository, bookLockService, stockValidator, pricingCalculator, stockAdjuster, paymentGatewayFactory, paymentGateway);

        verify(orderRepository, never()).save(any(OrderEntity.class));
    }

    @Test
    void placeOrderShouldReplayAfterCartLock() {

        OrderEntity order = createOrder(100L, EMAIL);
        order.setIdempotencyKey(KEY);
        order.setPaymentMethod(PaymentMethod.VISA);

        CartEntity cart = new CartEntity();
        cart.setId(10L);

        when(orderRepository.findByUserEmailAndIdempotencyKey(EMAIL, KEY)).thenReturn(Optional.empty(), Optional.of(order));

        when(cartRepository.findByUserEmailForUpdate(EMAIL)).thenReturn(Optional.of(cart));

        when(orderMapper.toResponse(order)).thenReturn(createOrderResponse(100L, OrderStatus.PLACED));

        PlaceOrderResult result = orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY);

        assertTrue(result.replayed());
        assertEquals(100L, result.order().id());

        verify(orderRepository, times(2)).findByUserEmailAndIdempotencyKey(EMAIL, KEY);

        verify(cartRepository).findByUserEmailForUpdate(EMAIL);

        verifyNoInteractions(bookLockService, stockValidator, pricingCalculator, stockAdjuster, paymentGatewayFactory, paymentGateway);

        verify(orderRepository, never()).save(any(OrderEntity.class));
    }

    @Test
    void placeOrderShouldRejectDifferentPaymentMethodForSameKey() {

        OrderEntity order = createOrder(100L, EMAIL);
        order.setIdempotencyKey(KEY);
        order.setPaymentMethod(PaymentMethod.VISA);

        when(orderRepository.findByUserEmailAndIdempotencyKey(EMAIL, KEY)).thenReturn(Optional.of(order));

        assertThrows(IdempotencyConflictException.class, () -> orderService.placeOrder(EMAIL, PaymentMethod.MASTERCARD, KEY));

        verifyNoInteractions(cartRepository, bookLockService, stockValidator, pricingCalculator, stockAdjuster, paymentGatewayFactory);
    }

    // ---------------- CHECKOUT FAILURES ----------------

    @Test
    void placeOrderShouldRejectMissingCart() {

        when(cartRepository.findByUserEmailForUpdate(EMAIL)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY));

        verifyNoInteractions(bookLockService, stockValidator, pricingCalculator, stockAdjuster, paymentGatewayFactory);
    }

    @Test
    void placeOrderShouldRejectEmptyCart() {

        CartEntity cart = new CartEntity();
        cart.setId(10L);
        cart.setItems(new ArrayList<>());

        when(cartRepository.findByUserEmailForUpdate(EMAIL)).thenReturn(Optional.of(cart));

        assertThrows(BadRequestException.class, () -> orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY));

        verifyNoInteractions(bookLockService, stockValidator, pricingCalculator, stockAdjuster, paymentGatewayFactory);
    }

    @Test
    void placeOrderShouldStopWhenStockValidationFails() {

        BookEntity book = createBook(1L, 1);
        CartEntity cart = createCart(book, 3);
        Map<Long, BookEntity> books = Map.of(1L, book);

        when(cartRepository.findByUserEmailForUpdate(EMAIL)).thenReturn(Optional.of(cart));

        when(bookLockService.lockBooks(List.of(1L))).thenReturn(books);

        doThrow(new InsufficientStockException("Insufficient stock")).when(stockValidator).validateStock(cart, books);

        assertThrows(InsufficientStockException.class, () -> orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY));

        verify(stockValidator).validateStock(cart, books);
        verifyNoInteractions(paymentGatewayFactory);

        verify(orderRepository, never()).save(any(OrderEntity.class));
    }

    @Test
    void placeOrderShouldNotCreateOrderWhenPaymentFails() {

        BookEntity book = createBook(1L, 10);
        CartEntity cart = createCart(book, 2);
        Map<Long, BookEntity> books = Map.of(1L, book);

        when(cartRepository.findByUserEmailForUpdate(EMAIL)).thenReturn(Optional.of(cart));

        when(bookLockService.lockBooks(List.of(1L))).thenReturn(books);

        when(pricingCalculator.calculateTotalAmount(cart, books)).thenReturn(TOTAL);

        when(paymentGatewayFactory.getGateway(PaymentMethod.VISA)).thenReturn(paymentGateway);

        when(paymentGateway.pay(TOTAL)).thenReturn(PaymentResult.failure("Payment declined"));

        assertThrows(PaymentFailedException.class, () -> orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY));

        assertEquals(1, cart.getItems().size());

        verify(stockAdjuster, never()).deductStock(any(OrderEntity.class), any());

        verify(orderRepository, never()).save(any(OrderEntity.class));
    }

    // ---------------- ORDER RETRIEVAL ----------------

    @Test
    void getMyOrdersShouldReturnOrderHistory() {

        OrderEntity order = createOrder(100L, EMAIL);

        Pageable pageable = PageRequest.of(0, 10);

        when(orderRepository.findByUserEmail(EMAIL, pageable)).thenReturn(new PageImpl<>(List.of(order), pageable, 1));

        when(orderMapper.toResponse(order)).thenReturn(createOrderResponse(100L, OrderStatus.PLACED));

        PageResponse<OrderResponse> result = orderService.getMyOrders(EMAIL, pageable);

        assertEquals(1, result.content().size());
        assertEquals(100L, result.content().get(0).id());
        assertEquals(1, result.totalElements());

        verify(orderRepository).findByUserEmail(EMAIL, pageable);
    }

    @Test
    void getOrderByIdShouldReturnOwnedOrder() {

        OrderEntity order = createOrder(100L, EMAIL);

        when(orderRepository.findById(100L)).thenReturn(Optional.of(order));

        when(orderMapper.toResponse(order)).thenReturn(createOrderResponse(100L, OrderStatus.PLACED));

        OrderResponse result = orderService.getOrderById(EMAIL, 100L);

        assertEquals(100L, result.id());
    }

    @Test
    void getOrderByIdShouldRejectAnotherUsersOrder() {

        OrderEntity order = createOrder(100L, OTHER_EMAIL);

        when(orderRepository.findById(100L)).thenReturn(Optional.of(order));

        assertThrows(ResourceNotFoundException.class, () -> orderService.getOrderById(EMAIL, 100L));

        verifyNoInteractions(orderMapper);
    }

    // ---------------- ORDER CANCELLATION ----------------

    @Test
    void cancelOrderShouldRestoreStockAndCancelOrder() {

        BookEntity book = createBook(1L, 5);
        OrderEntity order = createOrder(100L, EMAIL);

        order.getItems().add(OrderItemEntity.builder()
                .order(order)
                .book(book)
                .quantity(2)
                .unitPrice(PRICE)
                .build());

        Map<Long, BookEntity> books = Map.of(1L, book);

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));

        when(bookLockService.lockBooks(List.of(1L))).thenReturn(books);

        when(orderMapper.toResponse(order)).thenReturn(createOrderResponse(100L, OrderStatus.CANCELLED));

        when(paymentGatewayFactory.getGateway(PaymentMethod.VISA)).thenReturn(paymentGateway);

        when(paymentGateway.refund("TXN-123", TOTAL)).thenReturn(PaymentResult.success(null, "Refunded"));

        OrderResponse result = orderService.cancelOrder(EMAIL, 100L);

        assertEquals(OrderStatus.CANCELLED, result.status());
        assertEquals(OrderStatus.CANCELLED, order.getStatus());

        verify(bookLockService).lockBooks(List.of(1L));
        verify(stockAdjuster).restoreStock(order, books);

        verify(orderRepository, never()).save(any(OrderEntity.class));
    }

    @Test
    void cancelOrderShouldRefundPaymentUsingOriginalTransaction() {

        OrderEntity order = createOrder(100L, EMAIL);
        order.setPaymentMethod(PaymentMethod.MASTERCARD);
        order.setPaymentTransactionId("MC-777");

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));
        when(bookLockService.lockBooks(List.of())).thenReturn(Map.of());
        when(orderMapper.toResponse(order)).thenReturn(createOrderResponse(100L, OrderStatus.CANCELLED));
        when(paymentGatewayFactory.getGateway(PaymentMethod.MASTERCARD)).thenReturn(paymentGateway);
        when(paymentGateway.refund("MC-777", TOTAL)).thenReturn(PaymentResult.success(null, "Refunded"));

        orderService.cancelOrder(EMAIL, 100L);

        verify(paymentGateway).refund("MC-777", TOTAL);
    }

    @Test
    void cancelOrderShouldKeepOrderPlacedAndStockUntouchedWhenRefundFails() {

        OrderEntity order = createOrder(100L, EMAIL);

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));
        when(paymentGatewayFactory.getGateway(PaymentMethod.VISA)).thenReturn(paymentGateway);
        when(paymentGateway.refund("TXN-123", TOTAL)).thenReturn(PaymentResult.failure("Refund declined"));

        PaymentFailedException ex = assertThrows(PaymentFailedException.class,
                () -> orderService.cancelOrder(EMAIL, 100L));

        assertEquals("Refund declined", ex.getMessage());
        assertEquals(OrderStatus.PLACED, order.getStatus());

        verifyNoInteractions(stockAdjuster, orderMapper);
    }

    @Test
    void cancelOrderShouldSkipRefundForLegacyOrderWithoutTransactionId() {

        OrderEntity order = createOrder(100L, EMAIL);
        order.setPaymentTransactionId(null);

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));
        when(bookLockService.lockBooks(List.of())).thenReturn(Map.of());
        when(orderMapper.toResponse(order)).thenReturn(createOrderResponse(100L, OrderStatus.CANCELLED));

        orderService.cancelOrder(EMAIL, 100L);

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        verifyNoInteractions(paymentGatewayFactory, paymentGateway);
    }

    @Test
    void cancelOrderShouldNotRefundWhenOrderIsNotPlaced() {

        OrderEntity order = createOrder(100L, EMAIL);
        order.setStatus(OrderStatus.CANCELLED);

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));

        assertThrows(BadRequestException.class, () -> orderService.cancelOrder(EMAIL, 100L));

        verifyNoInteractions(paymentGatewayFactory, paymentGateway);
    }

    @Test
    void cancelOrderShouldRejectAlreadyCancelledOrder() {

        OrderEntity order = createOrder(100L, EMAIL);
        order.setStatus(OrderStatus.CANCELLED);

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));

        assertThrows(BadRequestException.class, () -> orderService.cancelOrder(EMAIL, 100L));

        verifyNoInteractions(bookLockService, stockAdjuster, orderMapper);
    }

    @Test
    void cancelOrderShouldRejectAnotherUsersOrder() {

        OrderEntity order = createOrder(100L, OTHER_EMAIL);

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));

        assertThrows(ResourceNotFoundException.class, () -> orderService.cancelOrder(EMAIL, 100L));

        verifyNoInteractions(bookLockService, stockAdjuster, orderMapper);
    }

    @Test
    void cancelOrderShouldRejectMissingOrder() {

        when(orderRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> orderService.cancelOrder(EMAIL, 999L));

        verifyNoInteractions(bookLockService, stockAdjuster);
    }

    // ---------------- TEST HELPERS ----------------

    private void mockCheckout(CartEntity cart, Map<Long, BookEntity> books, PaymentMethod paymentMethod) {

        when(cartRepository.findByUserEmailForUpdate(EMAIL)).thenReturn(Optional.of(cart));

        when(bookLockService.lockBooks(List.of(1L))).thenReturn(books);

        when(pricingCalculator.calculateTotalAmount(cart, books)).thenReturn(TOTAL);

        when(paymentGatewayFactory.getGateway(paymentMethod)).thenReturn(paymentGateway);

        when(paymentGateway.pay(TOTAL)).thenReturn(PaymentResult.success("TXN-123", "Success"));
    }

    private BookEntity createBook(Long id, int stock) {

        BookEntity book = new BookEntity();
        book.setId(id);
        book.setTitle("Effective Java");
        book.setPrice(PRICE);
        book.setStock(stock);

        return book;
    }

    private CartEntity createCart(BookEntity book, int quantity) {

        UserEntity user = new UserEntity();
        user.setId(1L);
        user.setEmail(EMAIL);

        CartEntity cart = CartEntity.builder().id(10L).user(user).build();

        cart.getItems().add(CartItemEntity.builder()
                .id(20L)
                .book(book)
                .cart(cart)
                .quantity(quantity)
                .build());

        return cart;
    }

    private OrderEntity createOrder(Long id, String email) {

        UserEntity user = new UserEntity();
        user.setId(1L);
        user.setEmail(email);

        return OrderEntity.builder()
                .id(id)
                .user(user)
                .status(OrderStatus.PLACED)
                .totalAmount(TOTAL)
                .paymentMethod(PaymentMethod.VISA)
                .paymentTransactionId("TXN-123")
                .build();
    }

    private OrderResponse createOrderResponse(Long id, OrderStatus status) {

        return new OrderResponse(
                id,
                LocalDateTime.of(2026, 11, 23, 10, 0),
                status,
                TOTAL,
                List.of()
        );
    }
}
