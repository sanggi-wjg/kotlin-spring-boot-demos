package com.raynor.demo.boiler.controller.coupon.dto

import com.raynor.demo.boiler.service.coupon.model.CouponCreateRequest
import jakarta.validation.constraints.Min
import java.math.BigDecimal
import java.time.Instant

data class CouponCreateRequestDto(
    val name: String,
    val discountAmount: BigDecimal?,
    val discountRate: BigDecimal?,
    val maxDiscountAmount: BigDecimal?,
    val minOrderAmount: BigDecimal,
    val usingStartedAt: Instant,
    val usingEndedAt: Instant,
    @Min(1)
    val maxIssueCount: Int,
) {
    fun toRequest(): CouponCreateRequest {
        return CouponCreateRequest(
            name = name,
            discountAmount = discountAmount,
            discountRate = discountRate,
            maxDiscountAmount = maxDiscountAmount,
            minOrderAmount = minOrderAmount,
            usingStartedAt = usingStartedAt,
            usingEndedAt = usingEndedAt,
            maxIssueCount = maxIssueCount,
        )
    }
}
