package com.project.bookstore.service.impl;

import com.project.bookstore.constants.OrderStatus;
import com.project.bookstore.constants.PaymentMethod;
import com.project.bookstore.constants.PaymentStatus;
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
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.mapper.OrderMapper;
import com.project.bookstore.repository.CartRepository;
import com.project.bookstore.repository.OrderRepository;
import com.project.bookstore.service.model.CheckoutReservation;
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
import static org.junit.jupiter.api.Assertions.assertSame;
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
class OrderCheckoutTransactionsTest {

    private static final String EMAIL = "user@example.com";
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
    private BookLockService bookLockService;

    @Mock
    private StockValidator stockValidator;

    @Mock
    private CartPricingCalculator pricingCalculator;

    @Mock
    private StockAdjuster stockAdjuster;

    private OrderCheckoutTransactions checkout;

    @BeforeEach
    void setUp() {
        checkout = new OrderCheckoutTransactions(
                orderRepository,
                cartRepository,
                orderMapper,
                bookLockService,
                stockValidator,
                pricingCalculator,
                stockAdjuster,
                new OrderFactory("Asia/Kolkata"),
                new OrderIdempotencyService(orderRepository, orderMapper));
    }

    // ---------------- RESERVE ----------------

    @Test
    void reserveShouldSavePendingOrderDeductStockAndClearCart() {
        BookEntity book = createBook(1L, 10);
        CartEntity cart = createCart(book, 2);
        CartItemEntity cartItem = cart.getItems().get(0);
        Map<Long, BookEntity> books = Map.of(1L, book);

        when(cartRepository.findByUserEmailForUpdate(EMAIL)).thenReturn(Optional.of(cart));
        when(bookLockService.lockBooks(List.of(1L))).thenReturn(books);
        when(pricingCalculator.calculateTotalAmount(cart, books)).thenReturn(TOTAL);
        when(orderRepository.save(any(OrderEntity.class))).thenAnswer(invocation -> {
            OrderEntity order = invocation.getArgument(0);
            order.setId(100L);
            return order;
        });

        CheckoutReservation reservation = checkout.reserve(EMAIL, PaymentMethod.VISA, KEY);

        assertFalse(reservation.isReplay());
        assertEquals(100L, reservation.orderId());
        assertEquals(0, TOTAL.compareTo(reservation.totalAmount()));

        ArgumentCaptor<OrderEntity> captor = ArgumentCaptor.forClass(OrderEntity.class);
        verify(orderRepository).save(captor.capture());
        OrderEntity saved = captor.getValue();

        assertEquals(OrderStatus.PENDING, saved.getStatus());
        assertEquals(PaymentStatus.PENDING, saved.getPaymentStatus());
        assertNull(saved.getPaymentError());
        assertNull(saved.getPaymentTransactionId());
        assertEquals(KEY, saved.getIdempotencyKey());
        assertEquals(PaymentMethod.VISA, saved.getPaymentMethod());
        assertEquals(0, TOTAL.compareTo(saved.getTotalAmount()));
        assertEquals(1, saved.getItems().size());
        assertEquals(2, saved.getItems().get(0).getQuantity());

        verify(stockValidator).validateStock(cart, books);
        verify(stockAdjuster).deductStock(saved, books);

        assertTrue(cart.getItems().isEmpty());
        assertNull(cartItem.getCart());
    }

    @Test
    void reserveShouldReplayExistingOrderWithoutTouchingCartOrStock() {
        OrderEntity order = createOrder(100L, OrderStatus.PLACED);
        order.setIdempotencyKey(KEY);

        when(orderRepository.findByUserEmailAndIdempotencyKey(EMAIL, KEY)).thenReturn(Optional.of(order));
        when(orderMapper.toResponse(order)).thenReturn(createOrderResponse(100L, OrderStatus.PLACED));

        CheckoutReservation reservation = checkout.reserve(EMAIL, PaymentMethod.VISA, KEY);

        assertTrue(reservation.isReplay());
        assertTrue(reservation.replay().replayed());
        assertEquals(100L, reservation.replay().order().id());

        verifyNoInteractions(cartRepository, bookLockService, stockValidator, pricingCalculator, stockAdjuster);
        verify(orderRepository, never()).save(any(OrderEntity.class));
    }

    @Test
    void reserveShouldReplayAfterCartLock() {
        OrderEntity order = createOrder(100L, OrderStatus.PENDING);
        order.setIdempotencyKey(KEY);

        CartEntity cart = new CartEntity();
        cart.setId(10L);

        when(orderRepository.findByUserEmailAndIdempotencyKey(EMAIL, KEY))
                .thenReturn(Optional.empty(), Optional.of(order));
        when(cartRepository.findByUserEmailForUpdate(EMAIL)).thenReturn(Optional.of(cart));
        when(orderMapper.toResponse(order)).thenReturn(createOrderResponse(100L, OrderStatus.PENDING));

        CheckoutReservation reservation = checkout.reserve(EMAIL, PaymentMethod.VISA, KEY);

        assertTrue(reservation.isReplay());
        verify(orderRepository, times(2)).findByUserEmailAndIdempotencyKey(EMAIL, KEY);
        verifyNoInteractions(bookLockService, stockValidator, pricingCalculator, stockAdjuster);
        verify(orderRepository, never()).save(any(OrderEntity.class));
    }

    @Test
    void reserveShouldRejectDifferentPaymentMethodForSameKey() {
        OrderEntity order = createOrder(100L, OrderStatus.PLACED);
        order.setIdempotencyKey(KEY);

        when(orderRepository.findByUserEmailAndIdempotencyKey(EMAIL, KEY)).thenReturn(Optional.of(order));

        assertThrows(IdempotencyConflictException.class,
                () -> checkout.reserve(EMAIL, PaymentMethod.MASTERCARD, KEY));

        verifyNoInteractions(cartRepository, bookLockService, stockValidator, pricingCalculator, stockAdjuster);
    }

    @Test
    void reserveShouldRejectMissingCart() {
        when(cartRepository.findByUserEmailForUpdate(EMAIL)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> checkout.reserve(EMAIL, PaymentMethod.VISA, KEY));

        verifyNoInteractions(bookLockService, stockValidator, pricingCalculator, stockAdjuster);
    }

    @Test
    void reserveShouldRejectEmptyCart() {
        CartEntity cart = new CartEntity();
        cart.setId(10L);
        cart.setItems(new ArrayList<>());

        when(cartRepository.findByUserEmailForUpdate(EMAIL)).thenReturn(Optional.of(cart));

        assertThrows(BadRequestException.class, () -> checkout.reserve(EMAIL, PaymentMethod.VISA, KEY));

        verifyNoInteractions(bookLockService, stockValidator, pricingCalculator, stockAdjuster);
    }

    @Test
    void reserveShouldNotSaveOrderWhenStockValidationFails() {
        BookEntity book = createBook(1L, 1);
        CartEntity cart = createCart(book, 3);
        Map<Long, BookEntity> books = Map.of(1L, book);

        when(cartRepository.findByUserEmailForUpdate(EMAIL)).thenReturn(Optional.of(cart));
        when(bookLockService.lockBooks(List.of(1L))).thenReturn(books);
        doThrow(new InsufficientStockException("Insufficient stock")).when(stockValidator).validateStock(cart, books);

        assertThrows(InsufficientStockException.class, () -> checkout.reserve(EMAIL, PaymentMethod.VISA, KEY));

        verify(orderRepository, never()).save(any(OrderEntity.class));
        verifyNoInteractions(stockAdjuster);
        assertEquals(1, cart.getItems().size());
    }

    // ---------------- CONFIRM ----------------

    @Test
    void confirmShouldMarkOrderPlacedAndStoreTransactionId() {
        OrderEntity order = createOrder(100L, OrderStatus.PENDING);
        order.setPaymentTransactionId(null);

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));
        when(orderMapper.toResponse(order)).thenReturn(createOrderResponse(100L, OrderStatus.PLACED));

        PlaceOrderResult result = checkout.confirm(100L, "TXN-123");

        assertFalse(result.replayed());
        assertEquals(100L, result.order().id());
        assertEquals(OrderStatus.PLACED, order.getStatus());
        assertEquals("TXN-123", order.getPaymentTransactionId());
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
        assertNull(order.getPaymentError());
    }

    @Test
    void confirmShouldRejectOrderThatIsNoLongerPending() {
        OrderEntity order = createOrder(100L, OrderStatus.CANCELLED);
        order.setPaymentTransactionId(null);

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));

        assertThrows(IllegalStateException.class, () -> checkout.confirm(100L, "TXN-123"));

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertNull(order.getPaymentTransactionId());
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
        verifyNoInteractions(orderMapper);
    }

    @Test
    void confirmShouldRejectMissingOrder() {
        when(orderRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> checkout.confirm(999L, "TXN-123"));
    }

    // ---------------- RELEASE ----------------

    @Test
    void releaseShouldCancelPendingOrderRestoreStockAndRestoreCartItems() {
        BookEntity book = createBook(1L, 8);
        OrderEntity order = createOrder(100L, OrderStatus.PENDING);
        order.getItems().add(createOrderItem(order, book, 2));

        CartEntity cart = CartEntity.builder().id(10L).user(order.getUser()).build();
        Map<Long, BookEntity> books = Map.of(1L, book);

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));
        when(cartRepository.findByUserEmailForUpdate(EMAIL)).thenReturn(Optional.of(cart));
        when(bookLockService.lockBooks(List.of(1L))).thenReturn(books);

        checkout.release(100L, PaymentStatus.FAILED, "Payment declined");

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(PaymentStatus.FAILED, order.getPaymentStatus());
        assertEquals("Payment declined", order.getPaymentError());
        verify(stockAdjuster).restoreStock(order, books);

        assertEquals(1, cart.getItems().size());
        CartItemEntity restored = cart.getItems().get(0);
        assertSame(book, restored.getBook());
        assertSame(cart, restored.getCart());
        assertEquals(2, restored.getQuantity());
    }

    @Test
    void releaseShouldMergeQuantityIntoExistingCartItem() {
        BookEntity book = createBook(1L, 8);
        OrderEntity order = createOrder(100L, OrderStatus.PENDING);
        order.getItems().add(createOrderItem(order, book, 2));

        CartEntity cart = createCart(book, 1);

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));
        when(cartRepository.findByUserEmailForUpdate(EMAIL)).thenReturn(Optional.of(cart));
        when(bookLockService.lockBooks(List.of(1L))).thenReturn(Map.of(1L, book));

        checkout.release(100L, PaymentStatus.FAILED, "Payment declined");

        assertEquals(1, cart.getItems().size());
        assertEquals(3, cart.getItems().get(0).getQuantity());
    }

    @Test
    void releaseShouldRecordRefundedWithoutErrorWhenChargeWasRefunded() {
        BookEntity book = createBook(1L, 8);
        OrderEntity order = createOrder(100L, OrderStatus.PENDING);
        order.setPaymentTransactionId("TXN-123");
        order.getItems().add(createOrderItem(order, book, 2));

        CartEntity cart = CartEntity.builder().id(10L).user(order.getUser()).build();

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));
        when(cartRepository.findByUserEmailForUpdate(EMAIL)).thenReturn(Optional.of(cart));
        when(bookLockService.lockBooks(List.of(1L))).thenReturn(Map.of(1L, book));

        checkout.release(100L, PaymentStatus.REFUNDED, null);

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(PaymentStatus.REFUNDED, order.getPaymentStatus());
        assertNull(order.getPaymentError());
    }

    @Test
    void releaseShouldRecordRefundFailedWithErrorWhenCompensatingRefundFailed() {
        OrderEntity order = createOrder(100L, OrderStatus.PENDING);
        order.setPaymentTransactionId("TXN-123");

        CartEntity cart = CartEntity.builder().id(10L).user(order.getUser()).build();

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));
        when(cartRepository.findByUserEmailForUpdate(EMAIL)).thenReturn(Optional.of(cart));
        when(bookLockService.lockBooks(List.of())).thenReturn(Map.of());

        checkout.release(100L, PaymentStatus.REFUND_FAILED, "Refund declined");

        assertEquals(PaymentStatus.REFUND_FAILED, order.getPaymentStatus());
        assertEquals("Refund declined", order.getPaymentError());
        assertEquals("TXN-123", order.getPaymentTransactionId());
    }

    @Test
    void releaseShouldTruncatePaymentErrorToColumnLength() {
        OrderEntity order = createOrder(100L, OrderStatus.PENDING);
        CartEntity cart = CartEntity.builder().id(10L).user(order.getUser()).build();

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));
        when(cartRepository.findByUserEmailForUpdate(EMAIL)).thenReturn(Optional.of(cart));
        when(bookLockService.lockBooks(List.of())).thenReturn(Map.of());

        checkout.release(100L, PaymentStatus.FAILED, "x".repeat(600));

        assertEquals(500, order.getPaymentError().length());
    }

    @Test
    void releaseShouldDoNothingWhenOrderIsNotPending() {
        OrderEntity order = createOrder(100L, OrderStatus.PLACED);

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));

        checkout.release(100L, PaymentStatus.FAILED, "Payment declined");

        assertEquals(OrderStatus.PLACED, order.getStatus());
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
        assertNull(order.getPaymentError());
        verifyNoInteractions(cartRepository, bookLockService, stockAdjuster);
    }

    // ---------------- TEST HELPERS ----------------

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

    private OrderEntity createOrder(Long id, OrderStatus status) {
        UserEntity user = new UserEntity();
        user.setId(1L);
        user.setEmail(EMAIL);

        return OrderEntity.builder()
                .id(id)
                .user(user)
                .status(status)
                .totalAmount(TOTAL)
                .paymentMethod(PaymentMethod.VISA)
                .paymentTransactionId("TXN-123")
                .paymentStatus(status == OrderStatus.PENDING ? PaymentStatus.PENDING : PaymentStatus.PAID)
                .build();
    }

    private OrderItemEntity createOrderItem(OrderEntity order, BookEntity book, int quantity) {
        return OrderItemEntity.builder()
                .order(order)
                .book(book)
                .quantity(quantity)
                .unitPrice(PRICE)
                .build();
    }

    private OrderResponse createOrderResponse(Long id, OrderStatus status) {
        return new OrderResponse(id, LocalDateTime.of(2026, 11, 23, 10, 0), status, TOTAL, List.of());
    }
}
