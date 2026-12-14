package com.raynor.demo.boiler.domain.order

import com.raynor.demo.boiler.domain.support.BaseEntity
import com.raynor.demo.boiler.domain.support.Money
import com.raynor.demo.boiler.domain.support.toMoney
import com.raynor.demo.boiler.domain.user.User
import jakarta.persistence.AttributeOverride
import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.Table

@Entity
@Table(name = "`order`")
open class Order(
    user: User,
    status: OrderStatus,
    amount: Money,
    couponDiscountAmount: Money,
) : BaseEntity() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    var user: User = user
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 64)
    var status: OrderStatus = status
        protected set

    @Embedded
    @AttributeOverride(name = "amount", column = Column(name = "amount", nullable = false, precision = 15, scale = 0))
    var amount: Money = amount
        protected set

    @Embedded
    @AttributeOverride(
        name = "amount",
        column = Column(name = "coupon_discount_amount", nullable = false, precision = 15, scale = 0),
    )
    var couponDiscountAmount: Money = couponDiscountAmount
        protected set

    @OneToMany(mappedBy = "order", fetch = FetchType.LAZY, cascade = [CascadeType.ALL], orphanRemoval = true)
    protected var mutableOrderItems: MutableList<OrderItem> = mutableListOf()

    val orderItems: List<OrderItem>
        get() = mutableOrderItems.toList()

    companion object {
        fun pending(
            user: User,
            orderItemLines: List<OrderItemLine>,
        ): Order {
            val orderItems = orderItemLines.map { line -> OrderItem.create(line.product, line.quantity) }
            val amount = orderItems.sumOf { it.amount.amount }

            val order = Order(
                user = user,
                status = OrderStatus.PENDING,
                amount = amount.toMoney(),
                couponDiscountAmount = Money.ZERO,
            )
            order.addOrderItems(orderItems)
            return order
        }
    }

    private fun addOrderItems(orderItems: List<OrderItem>) {
        orderItems.forEach { it.attachTo(this) }
        this.mutableOrderItems.addAll(orderItems)
    }

    fun isPaid(): Boolean {
        return when (this.status) {
            OrderStatus.NEW_ORDER,
            OrderStatus.SHIPPING,
            OrderStatus.SHIPPED,
            OrderStatus.CONFIRMED,
            -> true

            OrderStatus.PENDING,
            OrderStatus.PAY_FAILED,
            OrderStatus.CANCELED,
            -> false
        }
    }

    fun transitionTo(toStatus: OrderStatus) {
        when (toStatus) {
            OrderStatus.PENDING -> {
                throw IllegalStateException("Order status must not be transition to PENDING")
            }

            OrderStatus.PAY_FAILED -> {
                check(this.status == OrderStatus.PENDING) { "Order status must be PENDING to transition to PAY_FAILED" }
            }

            OrderStatus.NEW_ORDER -> {
                check(this.status == OrderStatus.PENDING) { "Order status must be PENDING to transition to NEW_ORDER" }
            }

            OrderStatus.SHIPPING -> {
                check(this.status == OrderStatus.NEW_ORDER) { "Order status must be NEW_ORDER to transition to SHIPPING" }
            }

            OrderStatus.SHIPPED -> {
                check(this.status == OrderStatus.SHIPPING) { "Order status must be SHIPPING to transition to SHIPPED" }
            }

            OrderStatus.CONFIRMED -> {
                check(this.status == OrderStatus.SHIPPED) { "Order status must be SHIPPED to transition to CONFIRMED" }
            }

            OrderStatus.CANCELED -> {
                check(this.status == OrderStatus.NEW_ORDER) { "Order status must be NEW_ORDER to transition to CANCELED" }
            }
        }
        this.status = toStatus
    }
}
