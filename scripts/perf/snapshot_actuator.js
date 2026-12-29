import http from 'k6/http';
import { check } from 'k6';

const perfEnv = JSON.parse(open('/results/perf-env.json'));
const ACTUATOR_URL = __ENV.ACTUATOR_URL || perfEnv.internalBaseUrl || 'http://backend:8080';
const CADDY_URL = __ENV.CADDY_URL || 'http://caddy:80';
const PHASE = __ENV.PHASE || 'snapshot';

export const options = {
  vus: 1,
  iterations: 1,
};

export default function () {
  // Verificar bloqueo de edge en Caddy sobre /actuator/metrics (tanto api.localhost como localhost -> 404)
  const edgeApiRes = http.get(`${CADDY_URL}/actuator/metrics`, {
    headers: { Host: 'api.localhost' },
  });
  const edgeAppRes = http.get(`${CADDY_URL}/actuator/metrics`, {
    headers: { Host: 'localhost' },
  });
  check(edgeApiRes, {
    'Edge Caddy (api.localhost) blocks /actuator/metrics with 404': (r) => r.status === 404,
  });
  check(edgeAppRes, {
    'Edge Caddy (localhost) blocks /actuator/metrics with 404': (r) => r.status === 404,
  });

  // Verificar rechazo sin token en backend interno
  const unauthRes = http.get(`${ACTUATOR_URL}/actuator/metrics`);
  check(unauthRes, {
    'Internal /actuator/metrics rejects unauthenticated with 401': (r) => r.status === 401,
  });

  const metricNames = [
    'hikaricp.connections.active',
    'hikaricp.connections.pending',
    'hikaricp.connections.idle',
    'hikaricp.connections.max',
    'jvm.memory.used',
    'jvm.threads.live',
    'process.cpu.usage',
    'system.cpu.usage',
  ];

  const metrics = {
    phase: PHASE,
    edgeApiMetricsStatus: edgeApiRes.status,
    edgeAppMetricsStatus: edgeAppRes.status,
    unauthMetricsStatus: unauthRes.status,
    values: {},
  };

  for (const name of metricNames) {
    const res = http.get(`${ACTUATOR_URL}/actuator/metrics/${name}`, {
      headers: { Authorization: `Bearer ${perfEnv.platformToken}` },
    });
    if (res.status === 200) {
      try {
        const body = res.json();
        metrics.values[name] = body.measurements && body.measurements.length > 0
          ? body.measurements[0].value
          : null;
      } catch (e) {
        metrics.values[name] = null;
      }
    } else {
      metrics.values[name] = `HTTP_${res.status}`;
    }
  }

  console.log(`ACTUATOR_SNAPSHOT_${PHASE}=${JSON.stringify(metrics)}`);
}
