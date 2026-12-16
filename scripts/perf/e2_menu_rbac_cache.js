import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter, Rate } from 'k6/metrics';
import { authHeaders } from './lib/helpers.js';

const perfEnv = JSON.parse(open('/results/perf-env.json'));
const BASE_URL = __ENV.BASE_URL || perfEnv.internalBaseUrl || 'http://backend:8080';

const etag304Hits = new Counter('e2_etag_304_hits');
const serverErrors = new Rate('e2_server_errors');

export const options = {
  scenarios: {
    warm_menu_rbac_bootstrap: {
      executor: 'constant-vus',
      vus: Number(__ENV.VUS || 30),
      duration: __ENV.DURATION || '20s',
    },
  },
  thresholds: {
    e2_server_errors: ['rate==0'],
    e2_etag_304_hits: ['count>=1'],
    http_req_duration: ['p(95)<200'],
  },
};

export function setup() {
  const token = perfEnv.restaurant.token;
  const res = http.get(`${BASE_URL}/api/v1/company/vertical-profile`, {
    headers: authHeaders(token),
  });
  const etag = res.headers['ETag'] || res.headers['Etag'] || '';
  return { token, etag };
}

export default function (data) {
  const headers = authHeaders(data.token);

  const profileRes = http.get(`${BASE_URL}/api/v1/company/vertical-profile`, {
    headers,
    tags: { endpoint: 'vertical_profile_200' },
  });
  serverErrors.add(profileRes.status >= 500);
  check(profileRes, {
    'E2 vertical-profile 200': (r) => r.status === 200,
  });

  if (data.etag) {
    const condRes = http.get(`${BASE_URL}/api/v1/company/vertical-profile`, {
      headers: Object.assign({}, headers, { 'If-None-Match': data.etag }),
      tags: { endpoint: 'vertical_profile_304' },
    });
    serverErrors.add(condRes.status >= 500);
    if (condRes.status === 304) {
      etag304Hits.add(1);
    }
    check(condRes, {
      'E2 conditional vertical-profile 304': (r) => r.status === 304,
    });
  }

  const companyRes = http.get(`${BASE_URL}/api/v1/company`, {
    headers,
    tags: { endpoint: 'company' },
  });
  serverErrors.add(companyRes.status >= 500);
  check(companyRes, { 'E2 company 200': (r) => r.status === 200 });

  const branchesRes = http.get(`${BASE_URL}/api/v1/branches`, {
    headers,
    tags: { endpoint: 'branches' },
  });
  serverErrors.add(branchesRes.status >= 500);
  check(branchesRes, { 'E2 branches 200': (r) => r.status === 200 });

  sleep(0.5);
}
