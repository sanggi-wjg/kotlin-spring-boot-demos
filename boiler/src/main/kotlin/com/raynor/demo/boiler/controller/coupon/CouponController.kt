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
         * [수요 - 공급 - 판단]
         *
         * 1초 동안 1,000명이 이벤트를 조회하고 100명이 쿠폰 발급을 요청. (디비 아토믹 업데이트 사용한다고 가정)
         * - 들어오는 요청: 조회 1,000 + 발급 100 => 1,100 RPS
         *
         * 수요
         * - 조회: 캐시 있으면 0 / 없으면 1,000 TPS
         * - 발급: 100 TPS
         *
         * 공급
         * - 트랜잭션 건당 처리 속도(컨넥션 풀 30개)
         *   - 10ms  -> 30 * 100 = 3,000 TPS
         *   - 25ms  -> 30 * 40  = 1,200 TPS
         *   - 50ms  -> 30 * 20  = 600 TPS
         *   - 100ms -> 30 * 10  = 300 TPS
         *   - 200ms -> 30 * 5   = 150 TPS
         *
         * 판단 (수요 / 공급)
         * - 조회: 1,000 < 3,000 TPS (10ms 가정)
         * - 발급: 100 > 40 TPS (25ms 가정)
         *   - 하나씩 처리하니 컨넥션 풀 30개를 동시 사용 불가하므로 30으로 다시 나눔 (계산하기 쉽게 락 부분만 따로 계산 하지는 않음))
         *
         * 결론
         * - 조회는 수용 가능하나 발급까지 디비만 사용한다면 병목 발생
         *
         * 만약 10초 정도 지속된다고 가정, 그러면 발급이 1000건 들어옴 (계산하기 쉽게 발급만 계산)
         * - 초당 40개 발급 가능하니 필요한건 1000 / 40 으로 요청 모두 처리에 25초 필요
         * - 마지막 요청에 10초에 들어온다면 25 - 10 으로 마지막 요청자는 15초 필요
         *  */
        couponFacadeService.issueLimitedCoupon(couponId, userId)
        return ResponseEntity.accepted().body(IssueLimitedCouponResponseDto(couponId = couponId))
    }
}
