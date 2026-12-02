package com.raynor.demo.boiler.service.coupon

import com.raynor.demo.boiler.infra.kafka.KafkaProducer
import com.raynor.demo.boiler.infra.kafka.event.LimitedCouponIssueEvent
import com.raynor.demo.boiler.infra.redis.lock.DistributedLockExecutor
import com.raynor.demo.boiler.service.coupon.model.UserCouponModel
import com.raynor.demo.boiler.shared.exception.NotIssuableCouponException
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.resilience.annotation.Retryable
import org.springframework.stereotype.Service

@Service
class CouponFacadeService(
    private val lockExecutor: DistributedLockExecutor,
    private val userCouponService: UserCouponService,
    private val couponService: CouponService,
    private val limitedCouponIssueService: LimitedCouponIssueService,
    private val kafkaProducer: KafkaProducer,
) {
    @Retryable(
        includes = [ObjectOptimisticLockingFailureException::class],
        maxRetries = 3,
        delay = 100L,
    )
    fun issueUserCoupon(
        couponId: Int,
        userId: Int,
    ): UserCouponModel {
        val lockKey = "coupon:$couponId"
        return lockExecutor.execute(lockKey, 10L, action = {
            userCouponService.issueUserCoupon(couponId, userId)
        })
    }

    fun issueLimitedCoupon(
        couponId: Int,
        userId: Int,
    ) {
        val coupon = couponService.getCouponById(couponId)
        if (!coupon.isIssuable) {
            throw NotIssuableCouponException()
        }

        limitedCouponIssueService.issueLimitedCoupon(couponId, userId, coupon.maxIssueCount)
        kafkaProducer.publishLimitedCouponIssueEvent(
            LimitedCouponIssueEvent(couponId, userId),
        )
    }
}
