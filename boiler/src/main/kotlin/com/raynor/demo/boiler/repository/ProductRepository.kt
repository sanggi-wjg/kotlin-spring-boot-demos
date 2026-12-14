package com.raynor.demo.boiler.repository

import com.querydsl.jpa.impl.JPAQueryFactory
import com.raynor.demo.boiler.domain.product.Product
import com.raynor.demo.boiler.domain.product.ProductStatus
import com.raynor.demo.boiler.domain.product.QProduct
import org.springframework.data.jpa.repository.JpaRepository

interface ProductRepository :
    JpaRepository<Product, Int>,
    ProductQueryDslRepository {
    fun findByIdAndDeletedAtIsNull(id: Int): Product?

    fun findAllByIdInAndDeletedAtIsNullAndStatus(
        ids: List<Int>,
        status: ProductStatus,
    ): List<Product>
}

interface ProductQueryDslRepository {
    fun findAllByCursor(
        size: Long,
        cursorId: Int?,
    ): List<Product>

    fun increaseStockQuantity(
        id: Int,
        quantity: Long,
    ): Long

    fun decreaseStockQuantity(
        id: Int,
        quantity: Long,
    ): Long
}

class ProductQueryDslRepositoryImpl(
    private val jpaQueryFactory: JPAQueryFactory,
) : ProductQueryDslRepository {

    private val product = QProduct.product

    override fun findAllByCursor(
        size: Long,
        cursorId: Int?,
    ): List<Product> {
        return jpaQueryFactory
            .selectFrom(product)
            .where(
                product.deletedAt.isNull,
                product.status.eq(ProductStatus.ON_SALE),
                cursorId?.let { product.id.lt(it) },
            )
            .orderBy(product.id.desc())
            .limit(size)
            .fetch()
    }

    override fun increaseStockQuantity(
        id: Int,
        quantity: Long,
    ): Long {
        return jpaQueryFactory
            .update(product)
            .set(product.stock.quantity, product.stock.quantity.add(quantity))
            .where(
                product.id.eq(id),
            )
            .execute()
    }

    override fun decreaseStockQuantity(
        id: Int,
        quantity: Long,
    ): Long {
        return jpaQueryFactory
            .update(product)
            .set(product.stock.quantity, product.stock.quantity.subtract(quantity))
            .where(
                product.id.eq(id),
                product.stock.quantity.goe(quantity),
            )
            .execute()
    }
}
