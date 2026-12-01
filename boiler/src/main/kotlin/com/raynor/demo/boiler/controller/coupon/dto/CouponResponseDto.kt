package com.raynor.demo.boiler.controller.coupon.dto

import com.raynor.demo.boiler.service.coupon.model.CouponModel
import java.math.BigDecimal
import java.time.Instant

data class CouponResponseDto(
    val id: Int,
    val name: String,
    val discountAmount: BigDecimal?,
    val discountRate: BigDecimal?,
    val maxDiscountAmount: BigDecimal?,
    val minOrderAmount: BigDecimal,
    val usingStartedAt: Instant,
    val usingExpiredAt: Instant,
    val maxIssueCount: Int,
) {
    companion object {
        fun fromModel(model: CouponModel): CouponResponseDto {
            return CouponResponseDto(
                id = model.id,
                name = model.name,
                discountAmount = model.discountAmount,
                discountRate = model.discountRate,
                maxDiscountAmount = model.maxDiscountAmount,
                minOrderAmount = model.minOrderAmount,
                usingStartedAt = model.usingStartedAt,
                usingExpiredAt = model.usingExpiredAt,
                maxIssueCount = model.maxIssueCount,
            )
        }
    }
}
