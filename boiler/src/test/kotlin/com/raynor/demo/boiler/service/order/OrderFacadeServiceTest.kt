package com.raynor.demo.boiler.service.order

import com.raynor.demo.boiler.domain.order.OrderStatus
import com.raynor.demo.boiler.infra.payment.FakePaymentClient
import com.raynor.demo.boiler.infra.payment.model.PaymentResult
import com.raynor.demo.boiler.repository.OrderItemRepository
import com.raynor.demo.boiler.repository.OrderRepository
import com.raynor.demo.boiler.repository.ProductRepository
import com.raynor.demo.boiler.repository.UserRepository
import com.raynor.demo.boiler.service.order.model.CreateOrderRequest
import com.raynor.demo.boiler.service.order.model.OrderModel
import com.raynor.demo.boiler.service.order.model.PaymentWebhookRequest
import com.raynor.demo.boiler.service.order.model.WebhookResult
import com.raynor.demo.boiler.shared.exception.InsufficientStockException
import com.raynor.demo.boiler.support.ServiceTestContext
import com.raynor.demo.boiler.support.fixture.ProductFixture
import com.raynor.demo.boiler.support.fixture.UserFixture
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.every
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.springframework.data.repository.findByIdOrNull
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

class OrderFacadeServiceTest(
    private val orderFacadeService: OrderFacadeService,
    private val orderService: OrderService,
    private val fakePaymentClient: FakePaymentClient,
    private val orderRepository: OrderRepository,
    private val orderItemRepository: OrderItemRepository,
    private val productRepository: ProductRepository,
    private val userRepository: UserRepository,
) : ServiceTestContext(
        {

            fun clear() {
                fakePaymentClient.clear()

                listOf(
                    orderItemRepository,
                    orderRepository,
                    productRepository,
                    userRepository,
                ).forEach {
                    it.deleteAllInBatch()
                }
            }

            beforeEach {
                clear()
            }

            afterTest {
                clear()
            }

            context("주문 생성") {

                test("단일") {
                    // given
                    val userId = 1
                    val request = CreateOrderRequest(
                        items = listOf(CreateOrderRequest.Item(10, 1)),
                        userCouponId = null,
                    )

                    val orderModel = OrderModel(id = 999)

                    // mock
                    every { orderService.createPendingOrder(userId, request) } returns orderModel

                    // when
                    val result = orderFacadeService.createOrder(userId, request)

                    // then
                    result shouldBe orderModel
                }

                test("재고 차감 동시성") {
                    // given
                    val user = userRepository.save(UserFixture.general())
                    val product = productRepository.save(ProductFixture.general(stockQuantity = 5L))
                    val request = CreateOrderRequest(
                        items = listOf(CreateOrderRequest.Item(product.id!!, 1)),
                        userCouponId = null,
                    )

                    val results = mutableListOf<OrderModel>()
                    val successCount = AtomicInteger(0)
                    val failureCount = AtomicInteger(0)
                    val latch = CountDownLatch(1)

                    // when
                    coroutineScope {
                        val jobs = (0 until 10).map {
                            async(Dispatchers.IO) {
                                latch.await()

                                runCatching {
                                    orderFacadeService.createOrder(userId = user.id!!, request = request)
                                }.onSuccess {
                                    results.add(it)
                                    successCount.incrementAndGet()
                                }.onFailure {
                                    failureCount.incrementAndGet()
                                }
                            }
                        }

                        latch.countDown()
                        jobs.awaitAll()
                    }

                    // then
                    successCount.get() shouldBe 5
                    failureCount.get() shouldBe 5
                    productRepository.findByIdOrNull(product.id!!).shouldNotBeNull().stock.quantity shouldBe 0L
                }

                test("여러 상품 중 하나라도 재고가 부족하면 전체 주문이 실패하고 재고는 그대로다") {
                    // given
                    val user = userRepository.save(UserFixture.general())
                    val enough = productRepository.save(ProductFixture.general(stockQuantity = 5L))
                    val shortage = productRepository.save(ProductFixture.general(stockQuantity = 1L))
                    val request = CreateOrderRequest(
                        items = listOf(
                            CreateOrderRequest.Item(enough.id!!, 2L),
                            CreateOrderRequest.Item(shortage.id!!, 2L),
                        ),
                        userCouponId = null,
                    )

                    // when
                    shouldThrow<InsufficientStockException> {
                        orderFacadeService.createOrder(user.id!!, request)
                    }

                    // then
                    productRepository.findByIdOrNull(enough.id!!).shouldNotBeNull().stock.quantity shouldBe 5L
                    productRepository.findByIdOrNull(shortage.id!!).shouldNotBeNull().stock.quantity shouldBe 1L
                    orderRepository.count() shouldBe 0L
                }
            }

            context("결제 웹훅") {

                fun pendingOrder(
                    stock: Long = 5L,
                    quantity: Long = 2L,
                ): Pair<OrderModel, Int> {
                    val user = userRepository.save(UserFixture.general())
                    val product = productRepository.save(ProductFixture.general(stockQuantity = stock))
                    val order = orderService.createPendingOrder(
                        userId = user.id!!,
                        request = CreateOrderRequest(
                            items = listOf(CreateOrderRequest.Item(product.id!!, quantity)),
                            userCouponId = null,
                        ),
                    )
                    return order to product.id!!
                }

                fun receiveWebhook(
                    orderId: Long,
                    status: PaymentResult.Status,
                ): WebhookResult {
                    fakePaymentClient.register(PaymentResult(orderId, status))
                    return orderFacadeService.handlePaymentWebhook(PaymentWebhookRequest(orderId))
                }

                fun orderStatusOf(orderId: Long) = orderRepository.findByIdOrNull(orderId).shouldNotBeNull().status

                fun stockOf(productId: Int) = productRepository.findByIdOrNull(productId).shouldNotBeNull().stock.quantity

                test("결제 완료 웹훅은 주문을 NEW_ORDER 로 바꾸고 재고는 차감된 채로 둔다") {
                    // given
                    val (order, productId) = pendingOrder(stock = 5L, quantity = 2L)

                    // when
                    val result = receiveWebhook(order.id, PaymentResult.Status.PAID)

                    // then
                    result.result shouldBe WebhookResult.Result.PROCESSED
                    result.orderStatus shouldBe OrderStatus.NEW_ORDER
                    orderStatusOf(order.id) shouldBe OrderStatus.NEW_ORDER
                    stockOf(productId) shouldBe 3L
                }

                test("결제 실패 웹훅은 주문을 PAY_FAILED 로 바꾸고 재고를 복구한다") {
                    // given
                    val (order, productId) = pendingOrder(stock = 5L, quantity = 2L)
                    stockOf(productId) shouldBe 3L

                    // when
                    val result = receiveWebhook(order.id, PaymentResult.Status.PAY_FAILED)

                    // then
                    result.result shouldBe WebhookResult.Result.PROCESSED
                    result.orderStatus shouldBe OrderStatus.PAY_FAILED
                    orderStatusOf(order.id) shouldBe OrderStatus.PAY_FAILED
                    stockOf(productId) shouldBe 5L
                }

                test("결제 완료 웹훅이 다시 오면 ALREADY_PROCESSED 를 돌려주고 상태는 그대로다") {
                    // given
                    val (order, _) = pendingOrder()
                    receiveWebhook(order.id, PaymentResult.Status.PAID)

                    // when
                    val result = receiveWebhook(order.id, PaymentResult.Status.PAID)

                    // then
                    result.result shouldBe WebhookResult.Result.ALREADY_PROCESSED
                    result.orderStatus shouldBe OrderStatus.NEW_ORDER
                    orderStatusOf(order.id) shouldBe OrderStatus.NEW_ORDER
                }

                test("결제 실패 웹훅이 다시 오면 ALREADY_PROCESSED 를 돌려주고 재고를 두 번 복구하지 않는다") {
                    // given
                    val (order, productId) = pendingOrder(stock = 5L, quantity = 2L)
                    receiveWebhook(order.id, PaymentResult.Status.PAY_FAILED)

                    // when
                    val result = receiveWebhook(order.id, PaymentResult.Status.PAY_FAILED)

                    // then
                    result.result shouldBe WebhookResult.Result.ALREADY_PROCESSED
                    result.orderStatus shouldBe OrderStatus.PAY_FAILED
                    stockOf(productId) shouldBe 5L
                }

                test("이미 결제 완료된 주문에 결제 실패 웹훅이 오면 FAILED 를 돌려주고 주문과 재고는 바뀌지 않는다") {
                    // given
                    val (order, productId) = pendingOrder(stock = 5L, quantity = 2L)
                    receiveWebhook(order.id, PaymentResult.Status.PAID)

                    // when
                    val result = receiveWebhook(order.id, PaymentResult.Status.PAY_FAILED)

                    // then
                    result.result shouldBe WebhookResult.Result.FAILED
                    orderStatusOf(order.id) shouldBe OrderStatus.NEW_ORDER
                    stockOf(productId) shouldBe 3L
                }

                test("이미 결제 실패한 주문에 결제 완료 웹훅이 오면 FAILED 를 돌려주고 주문과 재고는 바뀌지 않는다") {
                    // given
                    val (order, productId) = pendingOrder(stock = 5L, quantity = 2L)
                    receiveWebhook(order.id, PaymentResult.Status.PAY_FAILED)

                    // when
                    val result = receiveWebhook(order.id, PaymentResult.Status.PAID)

                    // then
                    result.result shouldBe WebhookResult.Result.FAILED
                    orderStatusOf(order.id) shouldBe OrderStatus.PAY_FAILED
                    stockOf(productId) shouldBe 5L
                }

                test("존재하지 않는 주문이면 FAILED 를 돌려준다") {
                    // when
                    val result = receiveWebhook(999_999L, PaymentResult.Status.PAID)

                    // then
                    result.result shouldBe WebhookResult.Result.FAILED
                    result.orderStatus shouldBe null
                }
            }
        },
    )
