import http from 'k6/http';
import { check } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://perf-app:8080';
const JWT_TOKEN = __ENV.JWT_TOKEN;

export const options = {
  stages: [
    { duration: '5s', target: 40 },
    { duration: '20s', target: 40 },
    { duration: '5s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<200'],
  },
};

export default function () {
  const id = `perf-${(__VU + __ITER) % 10 + 1}`;
  const res = http.get(`${BASE_URL}/games/${id}/details`, {
    headers: { Authorization: `Bearer ${JWT_TOKEN}` },
  });

  check(res, {
    'status is 200': (r) => r.status === 200,
  });
}
