package com.raynor.demo.boiler.domain.order

enum class OrderStatus {
    PENDING,
    PAY_FAILED,
    NEW_ORDER,
    SHIPPING,
    SHIPPED,
    CONFIRMED,
    CANCELED,
}
