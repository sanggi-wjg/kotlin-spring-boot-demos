package com.raynor.demo.boiler.service.coupon.model

import com.raynor.demo.boiler.domain.coupon.UserCoupon
import java.time.Instant

data class UserCouponModel(
    val id: Long,
    val usingStartedAt: Instant,
    val usingExpiredAt: Instant,
) {
    companion object {
        fun fromEntity(userCoupon: UserCoupon): UserCouponModel {
            return UserCouponModel(
                id = userCoupon.id!!,
                usingStartedAt = userCoupon.coupon.usingStartedAt,
                usingExpiredAt = userCoupon.coupon.usingExpiredAt,
            )
        }
    }
}
