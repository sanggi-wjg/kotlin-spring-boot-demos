package com.raynor.demo.boiler.controller.order

import com.raynor.demo.boiler.controller.order.dto.CreateOrderRequestDto
import com.raynor.demo.boiler.controller.order.dto.OrderResponseDto
import com.raynor.demo.boiler.controller.order.dto.PaymentWebhookRequestDto
import com.raynor.demo.boiler.controller.order.dto.PaymentWebhookResponseDto
import com.raynor.demo.boiler.controller.support.CursorPageResponseDto
import com.raynor.demo.boiler.domain.order.OrderStatus
import com.raynor.demo.boiler.service.order.OrderFacadeService
import com.raynor.demo.boiler.service.order.OrderService
import com.raynor.demo.boiler.service.order.model.CreateOrderRequest
import com.raynor.demo.boiler.service.order.model.PaymentWebhookRequest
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
        /*
         * TODO
         *  2. couponId
         *
         * 구현하지 않은 내용 (안할듯?)
         * 1. 타임아웃 등으로 PENDING 주문 배치 처리는 미구현
         * 2. 주문 취소나 환불은 미구현
         * 3. 그 외 주문 상태 변경
         *
         *
         *  [수요 - 공급 - 판단]
         * 1초에 100명 유저가 주문을 한다고 가정 (분산락 없을 때 가정)
         * - 들어오는 요청은 100 RPS
         *
         * 수요
         * - 다른 상품: 100 TPS
         * - 동일 상품: 100 TPS
         *
         * 공급
         * - 트랜잭션 건당 처리 속도(컨넥션 풀 30개)
         *   - 10ms  -> 30 * 100 -> 3,000 TPS
         *   - 25ms  -> 30 * 40  -> 1,200 TPS
         *   - 50ms  -> 30 * 20  -> 600 TPS
         *   - 90ms  -> 30 * 11  -> 330 TPS
         *   - 100ms -> 30 * 10  -> 300 TPS
         *   - 200ms -> 30 * 5   -> 150 TPS
         *
         * 판단
         * - 다른 상품: 100 TPS < 300 TPS (100ms 가정)
         *   - 쌉가능
         * - 동일 상품: 100 TPS
         *   - 공통 조회 90ms 가정, 300 TPS
         *   - 업데이트  10ms 가정, 100 TPS
         *   - MIN(300, 100) 100 TPS
         *
         * 동일상품을 레코드락:
         * 100ms -> 10 tps
         *
         * 결론
         * - 다른 상품, 동일 상품 모두 허용 가능하나 실제로 디비 컨넥션풀을 나눠서 사용한다고 하면 빡빡할 수 있음
         * */
        val request = CreateOrderRequest(
            items = request.items.map { CreateOrderRequest.Item(it.productId, it.quantity) }.sortedBy { it.productId },
            userCouponId = request.userCouponId,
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
        @RequestBody request: PaymentWebhookRequestDto,
    ): ResponseEntity<PaymentWebhookResponseDto> {
        // 구현의 단순함을 위해서 payload를 payment_key 등이 아니라 order_id로 단순화 하여 진행
        // ip나 signature 등은 검증 했다고 가정
        return orderFacadeService.handlePaymentWebhook(
            PaymentWebhookRequest(request.orderId),
        ).let { result ->
            ResponseEntity.ok(PaymentWebhookResponseDto.fromModel(result))
        }
    }
}
