package com.project.bookstore.service.impl;

import com.project.bookstore.constants.OrderStatus;
import com.project.bookstore.constants.PaymentMethod;
import com.project.bookstore.constants.PaymentStatus;
import com.project.bookstore.dto.common.PageResponse;
import com.project.bookstore.dto.order.OrderResponse;
import com.project.bookstore.entity.BookEntity;
import com.project.bookstore.entity.OrderEntity;
import com.project.bookstore.entity.OrderItemEntity;
import com.project.bookstore.entity.UserEntity;
import com.project.bookstore.exception.BadRequestException;
import com.project.bookstore.exception.InsufficientStockException;
import com.project.bookstore.exception.PaymentFailedException;
import com.project.bookstore.exception.ResourceNotFoundException;
import com.project.bookstore.mapper.OrderMapper;
import com.project.bookstore.payment.PaymentGateway;
import com.project.bookstore.payment.PaymentGatewayFactory;
import com.project.bookstore.payment.PaymentResult;
import com.project.bookstore.repository.OrderRepository;
import com.project.bookstore.service.model.CheckoutReservation;
import com.project.bookstore.service.model.PlaceOrderResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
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
    private OrderMapper orderMapper;

    @Mock
    private PaymentGatewayFactory paymentGatewayFactory;

    @Mock
    private PaymentGateway paymentGateway;

    @Mock
    private BookLockService bookLockService;

    @Mock
    private StockAdjuster stockAdjuster;

    @Mock
    private OrderCheckoutTransactions checkout;

    private OrderServiceImpl orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderServiceImpl(
                orderRepository,
                orderMapper,
                bookLockService,
                stockAdjuster,
                new OrderPaymentProcessor(paymentGatewayFactory),
                checkout);
    }

    // ---------------- PLACE ORDER ----------------

    @Test
    void placeOrderShouldReserveThenChargeThenConfirmInThatOrder() {

        PlaceOrderResult confirmed = new PlaceOrderResult(createOrderResponse(100L, OrderStatus.PLACED), false);

        when(checkout.reserve(EMAIL, PaymentMethod.VISA, KEY)).thenReturn(CheckoutReservation.pending(100L, TOTAL));
        when(paymentGatewayFactory.getGateway(PaymentMethod.VISA)).thenReturn(paymentGateway);
        when(paymentGateway.pay(TOTAL)).thenReturn(PaymentResult.success("TXN-123", "Success"));
        when(checkout.confirm(100L, "TXN-123")).thenReturn(confirmed);

        PlaceOrderResult result = orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY);

        assertSame(confirmed, result);
        assertFalse(result.replayed());

        InOrder inOrder = inOrder(checkout, paymentGateway);
        inOrder.verify(checkout).reserve(EMAIL, PaymentMethod.VISA, KEY);
        inOrder.verify(paymentGateway).pay(TOTAL);
        inOrder.verify(checkout).confirm(100L, "TXN-123");

        verify(checkout, never()).release(any(), any(), any());
    }

    @Test
    void placeOrderShouldNotRunInsideATransactionSoLocksAreNotHeldDuringTheGatewayCall() throws NoSuchMethodException {

        Method placeOrder = OrderServiceImpl.class.getMethod("placeOrder", String.class, PaymentMethod.class, String.class);

        Transactional transactional = AnnotatedElementUtils.findMergedAnnotation(placeOrder, Transactional.class);

        assertNotNull(transactional);
        assertEquals(Propagation.NOT_SUPPORTED, transactional.propagation());
    }

    @Test
    void placeOrderShouldReturnReplayWithoutChargingAgain() {

        PlaceOrderResult replay = new PlaceOrderResult(createOrderResponse(100L, OrderStatus.PLACED), true);

        when(checkout.reserve(EMAIL, PaymentMethod.VISA, KEY)).thenReturn(CheckoutReservation.replayOf(replay));

        PlaceOrderResult result = orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY);

        assertSame(replay, result);
        assertTrue(result.replayed());

        verifyNoInteractions(paymentGatewayFactory, paymentGateway);
        verify(checkout, never()).confirm(any(), anyString());
        verify(checkout, never()).release(any(), any(), any());
    }

    @Test
    void placeOrderShouldNotChargeWhenReservationFails() {

        when(checkout.reserve(EMAIL, PaymentMethod.VISA, KEY)).thenThrow(new InsufficientStockException("Insufficient stock"));

        assertThrows(InsufficientStockException.class, () -> orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY));

        verifyNoInteractions(paymentGatewayFactory, paymentGateway);
        verify(checkout, never()).release(any(), any(), any());
    }

    @Test
    void placeOrderShouldReleaseReservationWhenPaymentIsDeclined() {

        when(checkout.reserve(EMAIL, PaymentMethod.VISA, KEY)).thenReturn(CheckoutReservation.pending(100L, TOTAL));
        when(paymentGatewayFactory.getGateway(PaymentMethod.VISA)).thenReturn(paymentGateway);
        when(paymentGateway.pay(TOTAL)).thenReturn(PaymentResult.failure("Payment declined"));

        PaymentFailedException ex = assertThrows(PaymentFailedException.class,
                () -> orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY));

        assertEquals("Payment declined", ex.getMessage());

        verify(checkout).release(100L, PaymentStatus.FAILED, "Payment declined");
        verify(checkout, never()).confirm(any(), anyString());
        verify(paymentGateway, never()).refund(anyString(), any());
    }

    @Test
    void placeOrderShouldReleaseReservationWhenGatewayThrows() {

        IllegalStateException failure = new IllegalStateException("Gateway timeout");

        when(checkout.reserve(EMAIL, PaymentMethod.VISA, KEY)).thenReturn(CheckoutReservation.pending(100L, TOTAL));
        when(paymentGatewayFactory.getGateway(PaymentMethod.VISA)).thenReturn(paymentGateway);
        when(paymentGateway.pay(TOTAL)).thenThrow(failure);

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY));

        assertSame(failure, thrown);

        verify(checkout).release(100L, PaymentStatus.FAILED, "Gateway timeout");
        verify(checkout, never()).confirm(any(), anyString());
    }

    @Test
    void placeOrderShouldRefundAndReleaseWhenConfirmFailsAfterCharge() {

        IllegalStateException failure = new IllegalStateException("Database unavailable");

        when(checkout.reserve(EMAIL, PaymentMethod.VISA, KEY)).thenReturn(CheckoutReservation.pending(100L, TOTAL));
        when(paymentGatewayFactory.getGateway(PaymentMethod.VISA)).thenReturn(paymentGateway);
        when(paymentGateway.pay(TOTAL)).thenReturn(PaymentResult.success("TXN-123", "Success"));
        when(checkout.confirm(100L, "TXN-123")).thenThrow(failure);
        when(paymentGateway.refund("TXN-123", TOTAL)).thenReturn(PaymentResult.success(null, "Refunded"));

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY));

        assertSame(failure, thrown);

        verify(paymentGateway).refund("TXN-123", TOTAL);
        verify(checkout).release(100L, PaymentStatus.REFUNDED, null);
    }

    @Test
    void placeOrderShouldStillReleaseAndKeepOriginalErrorWhenCompensatingRefundFails() {

        IllegalStateException failure = new IllegalStateException("Database unavailable");

        when(checkout.reserve(EMAIL, PaymentMethod.VISA, KEY)).thenReturn(CheckoutReservation.pending(100L, TOTAL));
        when(paymentGatewayFactory.getGateway(PaymentMethod.VISA)).thenReturn(paymentGateway);
        when(paymentGateway.pay(TOTAL)).thenReturn(PaymentResult.success("TXN-123", "Success"));
        when(checkout.confirm(100L, "TXN-123")).thenThrow(failure);
        when(paymentGateway.refund("TXN-123", TOTAL)).thenReturn(PaymentResult.failure("Refund declined"));

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> orderService.placeOrder(EMAIL, PaymentMethod.VISA, KEY));

        assertSame(failure, thrown);
        assertEquals(1, thrown.getSuppressed().length);
        assertEquals("Refund declined", thrown.getSuppressed()[0].getMessage());

        verify(checkout).release(100L, PaymentStatus.REFUND_FAILED, "Refund declined");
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
        assertEquals(PaymentStatus.REFUNDED, order.getPaymentStatus());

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
        assertEquals(PaymentStatus.REFUNDED, order.getPaymentStatus());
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
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());

        verifyNoInteractions(stockAdjuster, orderMapper);
    }

    @Test
    void cancelOrderShouldSkipRefundForLegacyOrderWithoutTransactionId() {

        OrderEntity order = createOrder(100L, EMAIL);
        order.setPaymentTransactionId(null);
        order.setPaymentStatus(PaymentStatus.NOT_STARTED);

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));
        when(bookLockService.lockBooks(List.of())).thenReturn(Map.of());
        when(orderMapper.toResponse(order)).thenReturn(createOrderResponse(100L, OrderStatus.CANCELLED));

        orderService.cancelOrder(EMAIL, 100L);

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(PaymentStatus.NOT_STARTED, order.getPaymentStatus());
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
    void cancelOrderShouldRejectPendingOrder() {

        OrderEntity order = createOrder(100L, EMAIL);
        order.setStatus(OrderStatus.PENDING);
        order.setPaymentTransactionId(null);

        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));

        assertThrows(BadRequestException.class, () -> orderService.cancelOrder(EMAIL, 100L));

        assertEquals(OrderStatus.PENDING, order.getStatus());
        verifyNoInteractions(paymentGatewayFactory, paymentGateway, bookLockService, stockAdjuster);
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

    private BookEntity createBook(Long id, int stock) {

        BookEntity book = new BookEntity();
        book.setId(id);
        book.setTitle("Effective Java");
        book.setPrice(PRICE);
        book.setStock(stock);

        return book;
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
                .paymentStatus(PaymentStatus.PAID)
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
