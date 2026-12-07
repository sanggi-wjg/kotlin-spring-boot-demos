package com.raynor.demo.boiler.repository

import com.querydsl.jpa.impl.JPAQueryFactory
import com.raynor.demo.boiler.domain.coupon.QCoupon
import com.raynor.demo.boiler.domain.coupon.QUserCoupon
import com.raynor.demo.boiler.domain.coupon.UserCoupon
import org.springframework.data.jpa.repository.JpaRepository

interface UserCouponRepository :
    JpaRepository<UserCoupon, Long>,
    UserCouponQueryDslRepository {
    fun existsByUserIdAndCouponId(
        userId: Int,
        couponId: Int,
    ): Boolean
}

interface UserCouponQueryDslRepository {
    fun findAllByUserAndCursor(
        size: Long,
        cursorId: Long?,
        userId: Int,
    ): List<UserCoupon>
}

class UserCouponQueryDslRepositoryImpl(
    private val jpaQueryFactory: JPAQueryFactory,
) : UserCouponQueryDslRepository {
    private val userCoupon = QUserCoupon.userCoupon
    private val coupon = QCoupon.coupon

    override fun findAllByUserAndCursor(
        size: Long,
        cursorId: Long?,
        userId: Int,
    ): List<UserCoupon> {
        return jpaQueryFactory
            .selectFrom(userCoupon)
            .join(userCoupon.coupon, coupon).fetchJoin()
            .where(
                userCoupon.user.id.eq(userId),
                cursorId?.let { userCoupon.id.lt(it) },
            )
            .orderBy(userCoupon.id.desc())
            .limit(size)
            .fetch()
    }
}
