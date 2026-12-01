import http from 'k6/http';
import { check, sleep } from 'k6';
import { Trend } from 'k6/metrics';

// Step 5B script: gentle 1-VU cold-start vs warm probe for Render Free Tier.
// Iteration 0 measures the initial wake-up request; iterations 1..10 run sequentially once warm.
const RENDER_URL = __ENV.RENDER_URL;

const coldTrend = new Trend('render_cold_start_duration', true);
const warmTrend = new Trend('render_warm_duration', true);

export const options = {
  vus: 1,
  iterations: 11,
};

export default function () {
  const res = http.get(`${RENDER_URL}/actuator/health`, { timeout: '120s' });

  if (__ITER === 0) {
    coldTrend.add(res.timings.duration);
  } else {
    warmTrend.add(res.timings.duration);
  }

  check(res, {
    'health status 200': (r) => r.status === 200,
    'status UP': (r) => r.body && r.body.includes('UP'),
  });

  sleep(0.5);
}
