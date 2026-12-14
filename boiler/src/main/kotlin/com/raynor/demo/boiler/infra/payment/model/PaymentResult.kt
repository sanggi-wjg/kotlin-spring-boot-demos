package com.raynor.demo.boiler.infra.payment.model

data class PaymentResult(
    val orderId: Long,
    val status: Status,
) {
    enum class Status {
        PAID,
        PAY_FAILED,
    }
}
