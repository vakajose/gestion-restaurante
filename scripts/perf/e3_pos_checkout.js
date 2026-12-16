import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate } from 'k6/metrics';
import { authHeaders, uuidv4 } from './lib/helpers.js';

const perfEnv = JSON.parse(open('/results/perf-env.json'));
const BASE_URL = __ENV.BASE_URL || perfEnv.internalBaseUrl || 'http://backend:8080';

const serverErrors = new Rate('e3_server_errors');

export const options = {
  scenarios: {
    pos_checkout_flow: {
      executor: 'constant-vus',
      vus: Number(__ENV.VUS || 20),
      duration: __ENV.DURATION || '20s',
    },
  },
  thresholds: {
    e3_server_errors: ['rate==0'],
    http_req_duration: ['p(95)<300'],
  },
};

export default function () {
  const rest = perfEnv.restaurant;
  const headers = authHeaders(rest.token);

  const dishesRes = http.get(
    `${BASE_URL}/api/v1/catalog/dishes?branchId=${rest.branchId}`,
    { headers, tags: { endpoint: 'catalog_dishes' } }
  );
  serverErrors.add(dishesRes.status >= 500);
  check(dishesRes, { 'E3 catalog dishes 200': (r) => r.status === 200 });

  const dishesList = rest.dishes && rest.dishes.length ? rest.dishes : [{ id: rest.dishId, price: rest.dishPrice }];
  const selectedDish = dishesList[(__VU + __ITER) % dishesList.length];

  const orderRes = http.post(
    `${BASE_URL}/api/v1/pos/orders`,
    JSON.stringify({
      clientTransactionId: uuidv4(),
      branchId: rest.branchId,
      cashShiftId: rest.shiftId,
      paymentMethod: 'CASH',
      orderType: 'DINE_IN',
      items: [
        {
          dishId: selectedDish.id,
          quantity: 1,
          unitPrice: selectedDish.price,
        },
      ],
    }),
    { headers, tags: { endpoint: 'pos_checkout' } }
  );
  serverErrors.add(orderRes.status >= 500);
  check(orderRes, { 'E3 order created 201': (r) => r.status === 201 });

  sleep(1.0 + Math.random());
}
