package com.raynor.demo.boiler.controller.coupon.dto

import com.raynor.demo.boiler.service.coupon.model.UserCouponModel
import java.time.Instant

data class UserCouponResponseDto(
    val id: Long,
    val usingStartedAt: Instant,
    val usingExpiredAt: Instant,
) {
    companion object {
        fun fromModel(model: UserCouponModel) =
            UserCouponResponseDto(
                id = model.id,
                usingStartedAt = model.usingStartedAt,
                usingExpiredAt = model.usingExpiredAt,
            )
    }
}
