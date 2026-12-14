// 인기 상품 주문 생성 (모든 VU 가 같은 상품 1개를 주문) 응답 시간·락 경합 확인
// create-order.js 는 상품 100개에 부하가 분산되지만, 여기서는 한 상품의 락과 DB 행에 요청이 몰린다.
// 측정 조건: 워밍업 30초 후 DURATION 동안 측정
// 기대: 모두 201. 락 대기 시간(10초)을 넘기면 503 이 나며, order_lock_failed 로 따로 센다.
//
// 실행: k6 run -e PRODUCT_ID=1 -e VUS=50 -e DURATION=60s k6/create-order-hot-product.js
//
// 실행 전 초기화
//   UPDATE product SET stock_quantity = 1000000 WHERE id = {id};
// 실행 후 정합성 확인 (워밍업을 포함한 전체 order_created 건수만큼만 줄어야 한다)
//   SELECT 1000000 - stock_quantity FROM product WHERE id = {id};
//
// 비교할 지표 (Redisson 락 유무, VUS 별)
//   http_req_duration{scenario:measure} 의 p(95), order_lock_failed{scenario:measure}
//   처리량 = order_created{scenario:measure} 건수 / 측정 시간 (요약에 표시되는 초당 값은 워밍업 시간까지 나눈 값이라 쓰지 않는다)
import http from 'k6/http';
import {Counter} from 'k6/metrics';
import {createOrder, uniqueKey} from './lib/api.js';

const PRODUCT_ID = Number(__ENV.PRODUCT_ID || 1);
const VUS = Number(__ENV.VUS || 50);
const DURATION = __ENV.DURATION || '60s';

const orderCreated = new Counter('order_created');
const orderOutOfStock = new Counter('order_out_of_stock');
const orderLockFailed = new Counter('order_lock_failed');
const orderUnexpected = new Counter('order_unexpected');

http.setResponseCallback(http.expectedStatuses(201));

export const options = {
    scenarios: {
        warmup: {
            executor: 'constant-vus',
            vus: VUS,
            duration: '30s',
        },
        measure: {
            executor: 'constant-vus',
            vus: VUS,
            duration: DURATION,
            startTime: '30s', // 워밍업이 끝난 뒤 시작
        },
    },
    thresholds: {
        // 워밍업 구간은 제외하고 measure 시나리오만 판정한다
        'http_req_duration{scenario:measure}': ['p(95)<500'],
        'order_created{scenario:measure}': ['count>0'],
        'order_out_of_stock{scenario:measure}': ['count==0'],
        'order_lock_failed{scenario:measure}': ['count==0'],
        'order_unexpected{scenario:measure}': ['count==0'],
    },
};

export default function () {
    const res = createOrder(
        uniqueKey('create-order-hot', `${__VU}-${__ITER}`),
        [{productId: PRODUCT_ID, quantity: 1}],
    );

    if (res.status === 201) {
        orderCreated.add(1);
    } else if (res.status === 409) {
        orderOutOfStock.add(1);
    } else if (res.status === 503) {
        orderLockFailed.add(1);
    } else {
        orderUnexpected.add(1);
        console.error(`unexpected status=${res.status} body=${res.body}`);
    }
}
