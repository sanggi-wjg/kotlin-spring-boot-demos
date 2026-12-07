package com.raynor.demo.boiler.service.coupon

import com.raynor.demo.boiler.infra.kafka.KafkaGroupId
import com.raynor.demo.boiler.infra.kafka.KafkaTopic
import com.raynor.demo.boiler.infra.kafka.event.LimitedCouponIssueEvent
import com.raynor.demo.boiler.shared.exception.AlreadyIssuedCouponException
import org.slf4j.LoggerFactory
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper

@Service
class CouponConsumer(
    private val objectMapper: ObjectMapper,
    private val userCouponService: UserCouponService,
) {

    private val log = LoggerFactory.getLogger(CouponConsumer::class.java)

    @KafkaListener(
        topics = [KafkaTopic.LIMITED_COUPON_ISSUE],
        groupId = KafkaGroupId.LIMITED_COUPON_ISSUE,
    )
    fun consumeLimitedCouponIssue(message: String) {
        val event = objectMapper.readValue(message, LimitedCouponIssueEvent::class.java)
        try {
            userCouponService.issueUserCoupon(event.couponId, event.userId)
        } catch (e: AlreadyIssuedCouponException) {
            log.warn("User coupon already issued. userId={}, couponId={}", event.userId, event.couponId)
        }
    }
}
