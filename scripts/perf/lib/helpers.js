import http from 'k6/http';
import { check } from 'k6';

export function uuidv4() {
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, function (c) {
    const r = (Math.random() * 16) | 0;
    const v = c === 'x' ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
}

export function authHeaders(token, extra = {}) {
  return Object.assign(
    {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
    },
    extra
  );
}

export function loginTenant(baseUrl, tenantIdentifier, login, password, fakeIp) {
  const headers = { 'Content-Type': 'application/json' };
  if (fakeIp) {
    headers['X-Forwarded-For'] = fakeIp;
  }
  const res = http.post(
    `${baseUrl}/api/v1/auth/login`,
    JSON.stringify({ tenantIdentifier, login, password }),
    { headers }
  );
  check(res, {
    'tenant login status 200': (r) => r.status === 200,
  });
  return res.status === 200 ? res.json() : null;
}

export function loginPlatform(baseUrl, username, password, fakeIp) {
  const headers = { 'Content-Type': 'application/json' };
  if (fakeIp) {
    headers['X-Forwarded-For'] = fakeIp;
  }
  const res = http.post(
    `${baseUrl}/api/v1/backoffice/auth/login`,
    JSON.stringify({ login: username, password }),
    { headers }
  );
  check(res, {
    'platform login status 200': (r) => r.status === 200,
  });
  return res.status === 200 ? res.json() : null;
}

export function fetchActuatorMetric(actuatorBaseUrl, platformToken, metricName) {
  const res = http.get(`${actuatorBaseUrl}/actuator/metrics/${metricName}`, {
    headers: { Authorization: `Bearer ${platformToken}` },
  });
  if (res.status !== 200) {
    return null;
  }
  try {
    const body = res.json();
    const measurements = body.measurements || [];
    return measurements.length > 0 ? measurements[0].value : null;
  } catch (e) {
    return null;
  }
}

export function snapshotActuator(actuatorBaseUrl, platformToken) {
  if (!actuatorBaseUrl || !platformToken) {
    return {};
  }
  const names = [
    'hikaricp.connections.active',
    'hikaricp.connections.pending',
    'hikaricp.connections.max',
    'jvm.memory.used',
    'jvm.threads.live',
    'process.cpu.usage',
  ];
  const out = {};
  for (const name of names) {
    out[name] = fetchActuatorMetric(actuatorBaseUrl, platformToken, name);
  }
  return out;
}
