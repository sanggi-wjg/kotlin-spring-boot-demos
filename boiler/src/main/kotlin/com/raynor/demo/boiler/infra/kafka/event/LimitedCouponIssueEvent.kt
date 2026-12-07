package com.raynor.demo.boiler.infra.kafka.event

data class LimitedCouponIssueEvent(
    val couponId: Int,
    val userId: Int,
)
