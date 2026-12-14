package com.raynor.demo.boiler.controller.order.dto

import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min

data class CreateOrderRequestDto(
    val items: List<@Valid Item>,
    val userCouponId: Long?,
) {
    data class Item(
        @Min(1)
        val productId: Int,
        @Min(1) @Max(20)
        val quantity: Long,
    )
}
