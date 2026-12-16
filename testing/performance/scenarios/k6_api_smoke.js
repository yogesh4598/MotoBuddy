import http from 'k6/http';
import { check, sleep } from 'k6';

// Gradual stepped VU smoke profile (safe for local staging)
export const options = {
  stages: [
    { duration: '10s', target: 2 },
    { duration: '15s', target: 5 },
    { duration: '15s', target: 10 },
    { duration: '5s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.02'],
    http_req_duration: ['p(95)<800'],
  },
};

const API_BASE = __ENV.MOTOBUDDY_API_URL || 'http://localhost/motobuddy_api';
const AI_BASE = __ENV.MOTOBUDDY_AI_URL || 'http://127.0.0.1:8000';
const WEB_BASE = __ENV.MOTOBUDDY_WEB_URL || 'http://localhost:5173';

export default function () {
  const rHealth = http.get(`${API_BASE}/api/v1/health.php`);
  check(rHealth, { 'PHP health 200': (r) => r.status === 200 });

  const rWeb = http.get(`${WEB_BASE}/`);
  check(rWeb, { 'Web shell 200': (r) => r.status === 200 });

  const rAi = http.post(
    `${AI_BASE}/predict`,
    JSON.stringify({ message: 'engine oil interval', motorcycleModel: 'Royal Enfield Himalayan 450' }),
    { headers: { 'Content-Type': 'application/json' } }
  );
  check(rAi, { 'AI predict 200': (r) => r.status === 200 });

  sleep(0.5);
}
