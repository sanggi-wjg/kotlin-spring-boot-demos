# Boiler

## k6/create-order.js

### 아토믹 업데이트

- 응답 속도만 보면 분산락이 없는 편이 유리하다.

![img.png](./docs/.images/create-order-without-redis.png)

### 분산락 + 아토믹 업데이트

- 인기 상품에 주문이 몰릴 때 커넥션 풀을 보호하는 효과가 있다.
- 락은 트랜잭션 밖에서 기다리므로, 대기 중인 요청은 DB 커넥션을 잡지 않는다. 당연히 다른 API가 받는 영향도 줄어든다.

![img.png](./docs/.images/create-order-with-redis.png)

## k6/create-order-hot-product.js

### 아토믹 업데이트

- 응답속도와 처리량에서 분산락을 사용하는 것보다 유리하다.

![img.png](./docs/.images/create-order-hot-product-without-redis.png)

### 분산락 + 아토믹 업데이트

- 모든 주문이 락 하나를 두고 줄을 서기 때문에 응답이 느려지고, p95 목표(500ms)를 넘긴다.

![img.png](./docs/.images/create-order-hot-product-with-redis.png)
