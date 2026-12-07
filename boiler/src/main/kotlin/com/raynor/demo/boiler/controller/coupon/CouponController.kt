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
        couponFacadeService.issueLimitedCoupon(couponId, userId)
        return ResponseEntity.accepted().body(IssueLimitedCouponResponseDto(couponId = couponId))
    }
}
