package com.raynor.demo.boiler.service.coupon

import com.raynor.demo.boiler.domain.coupon.Coupon
import com.raynor.demo.boiler.domain.support.toMoney
import com.raynor.demo.boiler.infra.redis.config.CacheKey
import com.raynor.demo.boiler.repository.CouponRepository
import com.raynor.demo.boiler.service.coupon.model.CouponCreateRequest
import com.raynor.demo.boiler.service.coupon.model.CouponModel
import jakarta.persistence.EntityNotFoundException
import org.springframework.cache.annotation.CachePut
import org.springframework.cache.annotation.Cacheable
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class CouponService(
    private val couponRepository: CouponRepository,
) {

    @Cacheable(value = [CacheKey.COUPON], key = "#couponId", sync = true)
    fun getCouponById(couponId: Int): CouponModel {
        val coupon = couponRepository.findByIdOrNull(couponId)
            ?: throw EntityNotFoundException("찾을수 없는 쿠폰")
        return CouponModel.fromEntity(coupon)
    }

    @CachePut(value = [CacheKey.COUPON], key = "#result.id")
    @Transactional
    fun createCoupon(request: CouponCreateRequest): CouponModel {
        val coupon = Coupon(
            name = request.name,
            discountType = request.discountType,
            discountAmount = request.discountAmount?.toMoney(),
            discountRate = request.discountRate,
            maxDiscountAmount = request.maxDiscountAmount?.toMoney(),
            minOrderAmount = request.minOrderAmount.toMoney(),
            usingStartedAt = request.usingStartedAt,
            usingExpiredAt = request.usingEndedAt,
            maxIssueCount = request.maxIssueCount,
        )
        return couponRepository.save(coupon).let {
            CouponModel.fromEntity(it)
        }
    }
}
