import http from 'k6/http';
import { check, sleep } from 'k6';
import { Trend } from 'k6/metrics';
import exec from 'k6/execution';

// Staged ramp-up stress test: 100 -> 300 -> 600 -> 1000 concurrent VUs with realistic 1s mobile think time.
// Measures per-stage p50/p95 latency to expose the concurrency knee and server-layer bottlenecks.
const BASE_URL = __ENV.BASE_URL || 'http://perf-app:8080';
const JWT_TOKEN = __ENV.JWT_TOKEN;

const stage100Trend = new Trend('stage_100_vus_duration', true);
const stage300Trend = new Trend('stage_300_vus_duration', true);
const stage600Trend = new Trend('stage_600_vus_duration', true);
const stage1000Trend = new Trend('stage_1000_vus_duration', true);

export const options = {
  stages: [
    { duration: '5s', target: 100 },
    { duration: '12s', target: 100 },
    { duration: '5s', target: 300 },
    { duration: '12s', target: 300 },
    { duration: '5s', target: 600 },
    { duration: '12s', target: 600 },
    { duration: '5s', target: 1000 },
    { duration: '12s', target: 1000 },
    { duration: '5s', target: 0 },
  ],
};

export default function () {
  const id = `perf-${(__VU + __ITER) % 10 + 1}`;
  const res = http.get(`${BASE_URL}/games/${id}/details`, {
    headers: { Authorization: `Bearer ${JWT_TOKEN}` },
    timeout: '15s',
  });

  const elapsedMs = exec.instance.currentTestRunDuration;
  if (elapsedMs >= 5000 && elapsedMs < 17000) {
    stage100Trend.add(res.timings.duration);
  } else if (elapsedMs >= 22000 && elapsedMs < 34000) {
    stage300Trend.add(res.timings.duration);
  } else if (elapsedMs >= 39000 && elapsedMs < 51000) {
    stage600Trend.add(res.timings.duration);
  } else if (elapsedMs >= 56000 && elapsedMs < 68000) {
    stage1000Trend.add(res.timings.duration);
  }

  check(res, {
    'status is 200': (r) => r.status === 200,
  });

  sleep(1);
}
