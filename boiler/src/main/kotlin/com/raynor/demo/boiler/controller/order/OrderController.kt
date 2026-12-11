package com.raynor.demo.boiler.controller.order

import com.raynor.demo.boiler.controller.order.dto.CreateOrderRequestDto
import com.raynor.demo.boiler.controller.order.dto.OrderResponseDto
import com.raynor.demo.boiler.controller.order.dto.OrderWebhookRequestDto
import com.raynor.demo.boiler.controller.order.dto.OrderWebhookResponseDto
import com.raynor.demo.boiler.controller.support.CursorPageResponseDto
import com.raynor.demo.boiler.domain.order.OrderStatus
import com.raynor.demo.boiler.service.order.OrderFacadeService
import com.raynor.demo.boiler.service.order.OrderService
import com.raynor.demo.boiler.service.order.model.CreateOrderRequest
import com.raynor.demo.boiler.service.order.model.OrderWebhookRequest
import com.raynor.demo.boiler.shared.http.ApiHeaders
import com.raynor.demo.boiler.shared.idempotency.Idempotent
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.net.URI

@RestController
@RequestMapping("/api/v1/orders")
class OrderController(
    private val orderFacadeService: OrderFacadeService,
    private val orderService: OrderService,
) {
    @GetMapping("")
    fun getOrders(
        @Min(1) @Max(100)
        @RequestParam("size", required = false, defaultValue = "20") size: Int,
        @RequestParam("cursor", required = false) cursor: Long?,
        @RequestParam("orderStatus", required = false) orderStatus: List<OrderStatus>?,
        @RequestHeader(ApiHeaders.USER_ID) userId: Int,
    ): ResponseEntity<CursorPageResponseDto<Long, OrderResponseDto>> {
        return orderService.getUserOrders(size, cursor, userId, orderStatus).let { cursorSlice ->
            ResponseEntity.ok(
                CursorPageResponseDto(
                    hasNext = cursorSlice.hasNext,
                    nextCursor = cursorSlice.nextCursor,
                    items = cursorSlice.items.map { item -> OrderResponseDto.fromModel(item) },
                ),
            )
        }
    }

    @Idempotent
    @PostMapping("")
    fun createOrder(
        @RequestHeader(ApiHeaders.IDEMPOTENCY_KEY) idempotencyKey: String,
        @RequestHeader(ApiHeaders.USER_ID) userId: Int,
        @Valid @RequestBody request: CreateOrderRequestDto,
    ): ResponseEntity<OrderResponseDto> {
        // TODO idempotencyKey
        val request = CreateOrderRequest(
            request.items.map { item -> CreateOrderRequest.Item(item.productId, item.quantity) }
                .sortedBy { it.productId },
            request.userCouponId,
        )
        return orderFacadeService.createOrder(
            userId,
            request,
        ).let { order ->
            ResponseEntity.created(URI.create("/api/v1/orders/${order.id}")).body(
                OrderResponseDto.fromModel(order),
            )
        }
    }

    @PostMapping("/payments/webhook")
    fun handleOrderWebhook(
        @RequestBody request: OrderWebhookRequestDto,
    ): ResponseEntity<OrderWebhookResponseDto> {
        // 구현의 단순함을 위해서 payload를 payment_key 등이 아니라 order_id로 단순화 하여 진행
        // ip나 signature 등은 검증 했다고 가정
        val request = OrderWebhookRequest(request.orderId, request.status)
        return orderFacadeService.handleOrderWebhook(
            request,
        ).let { result ->
            ResponseEntity.ok(OrderWebhookResponseDto.fromModel(result))
        }
    }
}
