package com.raynor.demo.boiler.controller.coupon

import com.raynor.demo.boiler.controller.coupon.dto.CouponCreateRequestDto
import com.raynor.demo.boiler.controller.coupon.dto.CouponResponseDto
import com.raynor.demo.boiler.controller.coupon.dto.IssueLimitedCouponResponseDto
import com.raynor.demo.boiler.controller.coupon.dto.UserCouponResponseDto
import com.raynor.demo.boiler.service.coupon.CouponFacadeService
import com.raynor.demo.boiler.service.coupon.CouponService
import com.raynor.demo.boiler.shared.http.ApiHeaders
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.net.URI

@RestController
@RequestMapping("/api/v1")
class CouponController(
    private val couponFacadeService: CouponFacadeService,
    private val couponService: CouponService,
) {
    @PostMapping("/coupons/{couponId}/user-coupons")
    fun issueUserCoupon(
        @RequestHeader(ApiHeaders.USER_ID) userId: Int,
        @PathVariable("couponId") couponId: Int,
    ): ResponseEntity<UserCouponResponseDto> {
        return couponFacadeService.issueUserCoupon(
            couponId = couponId,
            userId = userId,
        ).let { userCoupon ->
            ResponseEntity
                .created(URI.create("/api/v1/users/me/coupons"))
                .body(UserCouponResponseDto.fromModel(userCoupon))
        }
    }

    @GetMapping("/coupons/{couponId}")
    fun getCoupon(
        @PathVariable("couponId") couponId: Int,
    ): ResponseEntity<CouponResponseDto> {
        return couponService.getCouponById(
            couponId = couponId,
        ).let { coupon ->
            ResponseEntity.ok(CouponResponseDto.fromModel(coupon))
        }
    }

    @PostMapping("/coupons")
    fun createCoupon(
        @Valid @RequestBody request: CouponCreateRequestDto,
    ): ResponseEntity<CouponResponseDto> {
        return couponService.createCoupon(
            request = request.toRequest(),
        ).let { coupon ->
            ResponseEntity
                .created(URI.create("/api/v1/coupons/${coupon.id}"))
                .body(CouponResponseDto.fromModel(coupon))
        }
    }

    @PostMapping("/coupons/{couponId}/limited-user-coupons")
    fun issueLimitedCoupon(
        @RequestHeader(ApiHeaders.USER_ID) userId: Int,
        @PathVariable("couponId") couponId: Int,
    ): ResponseEntity<IssueLimitedCouponResponseDto> {
        /*
         * 1초 동안 1,000명이 이벤트를 조회하고 100명이 쿠폰 발급을 요청,
         * - 들어오는 요청: 조회 1,000 + 발급 100 => 1,100 RPS
         *
         * 필요한 TPS
         * - 조회: 캐시 있으면 0 / 없으면 1,000
         * - 발급: 100
         *
         * 가능한 TPS (컨넥션 30개)
         * - 조회: 30 * 100 = 3,000
         * - 발급: 1 * 100 = 100
         *
         * 예상
         * - 조회: 1,000 < 3,000
         * - 발급: 100 < 100
         *
         * 트랜잭션 1건당 속도별 계산 (컨넥션 30개)
         * - 10ms: 초당 100건 처리 가능
         *   - 조회는 30 * 100 = 3,000 TPS
         *   - 발급은 1 * 100 = 100 TPS
         * - 50ms: 초당 20건 처리 가능
         *   - 조회는 30 * 20 = 600 TPS
         *   - 발급은 1 * 20 = 20 TPS
         *
         * 처리가 100ms 에 10건씩 지속적으로 발급 요청이 온다면 디비처리로는 힘듬
         *  */
        couponFacadeService.issueLimitedCoupon(couponId, userId)
        return ResponseEntity.accepted().body(IssueLimitedCouponResponseDto(couponId = couponId))
    }
}
