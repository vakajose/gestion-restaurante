import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter, Rate } from 'k6/metrics';

const perfEnv = JSON.parse(open('/results/perf-env.json'));
const BASE_URL = __ENV.BASE_URL || perfEnv.internalBaseUrl || 'http://backend:8080';

const rateLimited429 = new Counter('e1_rate_limited_429');
const serverErrors = new Rate('e1_server_errors');

export const options = {
  scenarios: {
    valid_login_and_refresh: {
      executor: 'constant-vus',
      vus: 2,
      duration: __ENV.DURATION || '15s',
      exec: 'validAuthFlow',
    },
    ratelimit_burst_probe: {
      executor: 'shared-iterations',
      vus: 1,
      iterations: 15,
      startTime: '2s',
      exec: 'rateLimitBurst',
    },
  },
  thresholds: {
    e1_server_errors: ['rate==0'],
    e1_rate_limited_429: ['count>=1'],
    http_req_duration: ['p(95)<500'],
  },
};

export function validAuthFlow() {
  const account = __VU % 2 === 1 ? perfEnv.restaurant : perfEnv.gym;
  const vuIp = `10.99.1.${__VU + 10}`;
  const loginRes = http.post(
    `${BASE_URL}/api/v1/auth/login`,
    JSON.stringify({
      tenantIdentifier: account.slug,
      login: account.username,
      password: account.password,
    }),
    {
      headers: {
        'Content-Type': 'application/json',
        'X-Forwarded-For': vuIp,
      },
      tags: { scenario: 'E1_LOGIN' },
    }
  );
  serverErrors.add(loginRes.status >= 500);

  const okLogin = check(loginRes, {
    'E1 login returns 200 or 429': (r) => r.status === 200 || r.status === 429,
  });

  if (okLogin && loginRes.status === 200) {
    const tokens = loginRes.json();
    const refreshRes = http.post(
      `${BASE_URL}/api/v1/auth/refresh`,
      JSON.stringify({ refreshToken: tokens.refreshToken }),
      {
        headers: {
          'Content-Type': 'application/json',
          'X-Requested-With': 'XMLHttpRequest',
          'X-Forwarded-For': vuIp,
        },
        tags: { scenario: 'E1_REFRESH' },
      }
    );
    serverErrors.add(refreshRes.status >= 500);
    check(refreshRes, {
      'E1 refresh returns 200 or 429': (r) => r.status === 200 || r.status === 429,
    });
  }
  sleep(3.5);
}

export function rateLimitBurst() {
  const attackIp = '10.250.250.99';
  const res = http.post(
    `${BASE_URL}/api/v1/auth/login`,
    JSON.stringify({
      tenantIdentifier: perfEnv.restaurant.slug,
      login: 'bruteforce_probe_user',
      password: __ENV.PROBE_PASSWORD || 'invalid-login-attempt',
    }),
    {
      headers: {
        'Content-Type': 'application/json',
        'X-Forwarded-For': attackIp,
      },
      tags: { scenario: 'E1_BRUTEFORCE_429' },
    }
  );
  serverErrors.add(res.status >= 500);
  if (res.status === 429) {
    rateLimited429.add(1);
  }
  check(res, {
    'E1 brute-force returns 401 or 429 (no 5xx)': (r) => r.status === 401 || r.status === 429,
  });
}
