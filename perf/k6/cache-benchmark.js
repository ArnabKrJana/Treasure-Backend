import http from 'k6/http';
import { check } from 'k6';
import { Trend } from 'k6/metrics';

const coldTrend = new Trend('cache_miss_duration', true);
const warmTrend = new Trend('cache_hit_duration', true);

const BASE_URL = __ENV.BASE_URL || 'http://perf-app:8080';
const JWT_TOKEN = __ENV.JWT_TOKEN;

export const options = {
  scenarios: {
    cache_miss_enrichment: {
      executor: 'per-vu-iterations',
      vus: 1,
      iterations: 10,
      exec: 'measureCacheMiss',
      startTime: '0s',
    },
    cache_hit_enrichment: {
      executor: 'constant-vus',
      vus: 20,
      duration: '15s',
      exec: 'measureCacheHit',
      startTime: '8s',
    },
  },
  thresholds: {
    http_req_failed: ['rate==0'],
  },
};

function authHeaders() {
  return { headers: { Authorization: `Bearer ${JWT_TOKEN}` } };
}

export function measureCacheMiss() {
  const id = `perf-${(__ITER % 10) + 1}`;
  const res = http.get(`${BASE_URL}/games/${id}/details`, authHeaders());
  coldTrend.add(res.timings.duration);
  check(res, {
    'miss status 200': (r) => r.status === 200,
    'miss enriched': (r) => r.json('developer') === 'Supergiant Games',
  });
}

export function measureCacheHit() {
  const id = `perf-${(__VU + __ITER) % 10 + 1}`;
  const res = http.get(`${BASE_URL}/games/${id}/details`, authHeaders());
  warmTrend.add(res.timings.duration);
  check(res, {
    'hit status 200': (r) => r.status === 200,
    'hit enriched': (r) => r.json('developer') === 'Supergiant Games',
  });
}
