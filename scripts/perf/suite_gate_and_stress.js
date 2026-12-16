import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate } from 'k6/metrics';
import { authHeaders, uuidv4 } from './lib/helpers.js';

const perfEnv = JSON.parse(open('/results/perf-env.json'));
const BASE_URL = __ENV.BASE_URL || perfEnv.internalBaseUrl || 'http://backend:8080';
const MODE = __ENV.MODE || 'gate';

const serverErrors = new Rate('suite_server_errors');
const unexpectedStatus = new Rate('suite_unexpected_status');

const gateStages = [
  { duration: '15s', target: 60 },
  { duration: '25s', target: 80 },
  { duration: '20s', target: 100 },
  { duration: '10s', target: 0 },
];

const stressStages = [
  { duration: '15s', target: 50 },
  { duration: '20s', target: 100 },
  { duration: '20s', target: 150 },
  { duration: '20s', target: 200 },
  { duration: '20s', target: 250 },
  { duration: '20s', target: 300 },
  { duration: '10s', target: 0 },
];

export const options = {
  scenarios: {
    mixed_workload: {
      executor: 'ramping-vus',
      startVUs: 10,
      stages: MODE === 'stress' ? stressStages : gateStages,
      gracefulRampDown: '5s',
    },
  },
  thresholds:
    MODE === 'stress'
      ? {
          suite_server_errors: ['rate<0.05'],
        }
      : {
          suite_server_errors: ['rate==0'],
          suite_unexpected_status: ['rate<0.01'],
          http_req_duration: ['p(95)<300'],
        },
};

export function setup() {
  const res = http.get(`${BASE_URL}/api/v1/company/vertical-profile`, {
    headers: authHeaders(perfEnv.restaurant.token),
  });
  return {
    etag: res.headers['ETag'] || res.headers['Etag'] || '',
  };
}

export default function (data) {
  const roll = Math.random();

  if (roll < 0.40) {
    // E2 (40%): Bootstrap Menú/RBAC cálido + ETag 304
    const headers = authHeaders(perfEnv.restaurant.token);
    if (data.etag && Math.random() < 0.5) {
      headers['If-None-Match'] = data.etag;
    }
    const r = http.get(`${BASE_URL}/api/v1/company/vertical-profile`, {
      headers,
      tags: { scenario: 'E2_MENU_RBAC' },
    });
    serverErrors.add(r.status >= 500);
    unexpectedStatus.add(r.status !== 200 && r.status !== 304);
    check(r, { 'E2 200/304': (res) => res.status === 200 || res.status === 304 });
  } else if (roll < 0.75) {
    // E3 (35%): Flujo POS (catálogo + venta idempotente)
    const rest = perfEnv.restaurant;
    const headers = authHeaders(rest.token);
    const r1 = http.get(`${BASE_URL}/api/v1/catalog/dishes?branchId=${rest.branchId}`, {
      headers,
      tags: { scenario: 'E3_POS_CATALOG' },
    });
    serverErrors.add(r1.status >= 500);
    unexpectedStatus.add(r1.status !== 200);

    const dishesList = rest.dishes && rest.dishes.length ? rest.dishes : [{ id: rest.dishId, price: rest.dishPrice }];
    const selectedDish = dishesList[(__VU + __ITER) % dishesList.length];

    const r2 = http.post(
      `${BASE_URL}/api/v1/pos/orders`,
      JSON.stringify({
        clientTransactionId: uuidv4(),
        branchId: rest.branchId,
        cashShiftId: rest.shiftId,
        paymentMethod: 'CASH',
        orderType: 'DINE_IN',
        items: [{ dishId: selectedDish.id, quantity: 1, unitPrice: selectedDish.price }],
      }),
      { headers, tags: { scenario: 'E3_POS_CHECKOUT' } }
    );
    serverErrors.add(r2.status >= 500);
    unexpectedStatus.add(r2.status !== 201);
    check(r2, { 'E3 order 201': (res) => res.status === 201 });
  } else if (roll < 0.95) {
    // E4 (20%): Gimnasio Check-in + logs
    const gym = perfEnv.gym;
    const headers = authHeaders(gym.token);
    const member = gym.customers[(__VU - 1) % gym.customers.length];
    const r = http.post(
      `${BASE_URL}/api/v1/access/check-in`,
      JSON.stringify({
        branchId: gym.branchId,
        credentialType: 'QR_CAMERA',
        credentialValue: member.qrToken,
        clientEventId: uuidv4(),
      }),
      { headers, tags: { scenario: 'E4_GYM_CHECKIN' } }
    );
    serverErrors.add(r.status >= 500);
    unexpectedStatus.add(r.status !== 200);
    check(r, { 'E4 check-in 200': (res) => res.status === 200 });
  } else {
    // E1 (5%): Public check-slug edge probe + auth rate-limit verification (no 5xx)
    const vuIp = `10.88.${(__VU % 50) + 1}.${(__ITER % 200) + 1}`;
    const r = http.get(
      `${BASE_URL}/api/v1/auth/check-slug?slug=${perfEnv.restaurant.slug}`,
      {
        headers: {
          'X-Forwarded-For': vuIp,
        },
        tags: { scenario: 'E1_AUTH_PUBLIC' },
      }
    );
    serverErrors.add(r.status >= 500);
    unexpectedStatus.add(r.status !== 200 && r.status !== 429);
    check(r, { 'E1 200/429': (res) => res.status === 200 || res.status === 429 });
  }

  // Think-time humano realista para Gate; menor pausa en Stress
  if (MODE === 'stress') {
    sleep(0.2 + Math.random() * 0.4);
  } else {
    sleep(1.0 + Math.random() * 2.0);
  }
}
