import http from 'k6/http';
import { check, sleep } from 'k6';

// Step 5B script: gentle smoke & cold-start check for Render Free Tier AFTER you deploy.
// Run only 1 VU so you do not trigger Render throttling or external API rate limits.
const RENDER_URL = __ENV.RENDER_URL;

export const options = {
  scenarios: {
    cold_probe: {
      executor: 'per-vu-iterations',
      vus: 1,
      iterations: 1,
      exec: 'probeHealth',
    },
    warm_probes: {
      executor: 'per-vu-iterations',
      vus: 1,
      iterations: 10,
      exec: 'probeHealth',
      startTime: '5s',
    },
  },
};

export function probeHealth() {
  const res = http.get(`${RENDER_URL}/actuator/health`, { timeout: '90s' });
  check(res, {
    'health status 200': (r) => r.status === 200,
    'status UP': (r) => r.body && r.body.includes('UP'),
  });
  sleep(0.5);
}
