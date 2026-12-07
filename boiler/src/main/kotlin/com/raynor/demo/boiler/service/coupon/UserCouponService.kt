package com.raynor.demo.boiler.service.coupon

import com.raynor.demo.boiler.domain.coupon.UserCoupon
import com.raynor.demo.boiler.repository.CouponRepository
import com.raynor.demo.boiler.repository.UserCouponRepository
import com.raynor.demo.boiler.repository.UserRepository
import com.raynor.demo.boiler.service.coupon.model.UserCouponModel
import com.raynor.demo.boiler.service.support.CursorSlice
import com.raynor.demo.boiler.shared.exception.AlreadyIssuedCouponException
import com.raynor.demo.boiler.shared.exception.NotIssuableCouponException
import jakarta.persistence.EntityNotFoundException
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class UserCouponService(
    private val couponRepository: CouponRepository,
    private val userCouponRepository: UserCouponRepository,
    private val userRepository: UserRepository,
) {
    @Transactional
    fun issueUserCoupon(
        couponId: Int,
        userId: Int,
    ): UserCouponModel {
        val coupon = couponRepository.findByIdAndDeletedAtIsNull(couponId)
            ?: throw EntityNotFoundException("쿠폰을 찾을 수 없습니다: $couponId")
        val user = userRepository.findByIdOrNull(userId)
            ?: throw EntityNotFoundException("유저를 찾을 수 없습니다: $userId")

        if (!coupon.isIssuable()) {
            throw NotIssuableCouponException()
        }
        if (userCouponRepository.existsByUserIdAndCouponId(userId = userId, couponId = couponId)) {
            throw AlreadyIssuedCouponException()
        }

        coupon.increaseCurrentIssueCount()
        return userCouponRepository.save(
            UserCoupon(
                coupon = coupon,
                user = user,
            ),
        ).let {
            UserCouponModel.fromEntity(it)
        }
    }

    @Transactional(readOnly = true)
    fun getUserCoupons(
        size: Int,
        cursor: Long?,
        userId: Int,
    ): CursorSlice<Long, UserCouponModel> {
        val userCoupons = userCouponRepository.findAllByUserAndCursor(
            size = size.toLong() + 1,
            cursorId = cursor,
            userId = userId,
        )
        val items = userCoupons.take(size).map { UserCouponModel.fromEntity(it) }
        return CursorSlice(
            hasNext = userCoupons.size > size,
            nextCursor = items.lastOrNull()?.id,
            items = items,
        )
    }

    @Transactional(readOnly = true)
    fun isIssuableCoupon(
        couponId: Int,
        userId: Int,
    ) {
        val coupon = couponRepository.findByIdAndDeletedAtIsNull(couponId)
            ?: throw EntityNotFoundException("잘못된 쿠폰 번호 입니다.")
    }
}
