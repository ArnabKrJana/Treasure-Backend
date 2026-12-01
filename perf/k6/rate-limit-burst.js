import http from 'k6/http';
import { Counter } from 'k6/metrics';
import { check } from 'k6';

const allowedCount = new Counter('rate_limit_allowed');
const blocked429Count = new Counter('rate_limit_429_blocked');

const BASE_URL = __ENV.BASE_URL || 'http://perf-app:8080';
const JWT_TOKEN = __ENV.JWT_TOKEN;

export const options = {
  scenarios: {
    burst_100: {
      executor: 'shared-iterations',
      vus: 20,
      iterations: 100,
      maxDuration: '10s',
    },
  },
};

export default function () {
  const res = http.get(`${BASE_URL}/games/deals?category=HOT_DEALS&page=0&size=10`, {
    headers: {
      Authorization: `Bearer ${JWT_TOKEN}`,
    },
  });

  if (res.status === 200) {
    allowedCount.add(1);
  } else if (res.status === 429) {
    blocked429Count.add(1);
  }

  check(res, {
    'status is 200 or 429': (r) => r.status === 200 || r.status === 429,
    '429 includes Retry-After header': (r) => r.status !== 429 || r.headers['X-Ratelimit-Retry-After'] !== undefined,
  });
}
