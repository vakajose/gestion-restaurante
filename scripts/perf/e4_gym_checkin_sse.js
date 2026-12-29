import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate } from 'k6/metrics';
import { authHeaders, uuidv4 } from './lib/helpers.js';

const perfEnv = JSON.parse(open('/results/perf-env.json'));
const BASE_URL = __ENV.BASE_URL || perfEnv.internalBaseUrl || 'http://backend:8080';

const serverErrors = new Rate('e4_server_errors');

export const options = {
  scenarios: {
    gym_access_reception: {
      executor: 'constant-vus',
      vus: Number(__ENV.VUS || 15),
      duration: __ENV.DURATION || '20s',
    },
  },
  thresholds: {
    e4_server_errors: ['rate==0'],
    http_req_duration: ['p(95)<300'],
  },
};

export default function () {
  const gym = perfEnv.gym;
  const headers = authHeaders(gym.token);
  const member = gym.customers[(__VU - 1) % gym.customers.length];

  const checkInRes = http.post(
    `${BASE_URL}/api/v1/access/check-in`,
    JSON.stringify({
      branchId: gym.branchId,
      credentialType: 'QR_CAMERA',
      credentialValue: member.qrToken,
      clientEventId: uuidv4(),
    }),
    { headers, tags: { endpoint: 'gym_checkin' } }
  );
  serverErrors.add(checkInRes.status >= 500);
  check(checkInRes, {
    'E4 check-in 200': (r) => r.status === 200,
    'E4 check-in granted': (r) => r.status === 200 && r.json('decision') === 'GRANTED',
  });

  const logsRes = http.get(
    `${BASE_URL}/api/v1/access/logs?branchId=${gym.branchId}&page=0&size=20`,
    { headers, tags: { endpoint: 'gym_logs' } }
  );
  serverErrors.add(logsRes.status >= 500);
  check(logsRes, { 'E4 logs 200': (r) => r.status === 200 });

  sleep(0.8 + Math.random());
}
