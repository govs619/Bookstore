
package com.project.bookstore.controller;

import com.project.bookstore.dto.common.PageResponse;
import com.project.bookstore.dto.order.OrderResponse;
import com.project.bookstore.dto.order.PlaceOrderRequest;
import com.project.bookstore.service.OrderService;
import com.project.bookstore.service.model.PlaceOrderResult;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static com.project.bookstore.constants.ApiPaths.IDEMPOTENCY_KEY_HEADER;
import static com.project.bookstore.constants.ApiPaths.ORDERS;
import static com.project.bookstore.constants.PaginationConstants.ORDERS_DEFAULT_PAGE_SIZE;
import static com.project.bookstore.constants.PaginationConstants.ORDERS_DEFAULT_SORT;

@RestController
@RequestMapping(ORDERS)
@RequiredArgsConstructor
@Slf4j
@Tag(
        name = "Order Management",
        description = "APIs for placing orders and retrieving order history"
)
@Validated
public class OrderController {

    private static final String UUID_PATTERN =
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$";

    private final OrderService orderService;


    @PostMapping
    public ResponseEntity<OrderResponse> placeOrder(@AuthenticationPrincipal UserDetails userDetails,
                                                    @RequestHeader(IDEMPOTENCY_KEY_HEADER)
                                                    @Pattern(regexp = UUID_PATTERN, message = "Idempotency key must be a valid UUID")
                                                    String idempotencyKey,
                                                    @Valid @RequestBody PlaceOrderRequest request) {
        log.info("Received request to place order using {}", request.paymentMethod());
        PlaceOrderResult result = orderService.placeOrder(userDetails.getUsername(), request.paymentMethod(), idempotencyKey);

        HttpStatus status = result.replayed()
                ? HttpStatus.OK
                : HttpStatus.CREATED;

        return ResponseEntity.status(status).body(result.order());
    }


    @GetMapping
    public PageResponse<OrderResponse> getMyOrders(
            @AuthenticationPrincipal UserDetails userDetails,
            @ParameterObject @PageableDefault(size = ORDERS_DEFAULT_PAGE_SIZE, sort = ORDERS_DEFAULT_SORT, direction = Sort.Direction.DESC) Pageable pageable) {
        log.info("Received request to retrieve order history");
        return orderService.getMyOrders(userDetails.getUsername(), pageable);
    }

    @GetMapping("/{orderId}")
    public OrderResponse getOrderById(@AuthenticationPrincipal UserDetails userDetails, @PathVariable Long orderId) {
        log.info("Received request to retrieve order id: {}", orderId);
        return orderService.getOrderById(userDetails.getUsername(), orderId);
    }

    @PatchMapping("/{orderId}/cancel")
    public OrderResponse cancelOrder(@AuthenticationPrincipal UserDetails userDetails, @PathVariable Long orderId) {
        log.info("Received request to cancel order id: {}", orderId);
        return orderService.cancelOrder(userDetails.getUsername(), orderId);
    }
}
