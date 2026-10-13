import http from 'k6/http';
import { check } from 'k6';
import { SharedArray } from 'k6/data';

const BASE = __ENV.BASE || 'http://localhost:8080';
const TENANT = __ENV.TENANT || 'stxaviers';
const EXAM_ID = __ENV.EXAM_ID;
const CANDIDATES = new SharedArray('candidates', () => JSON.parse(open(__ENV.CANDIDATES_FILE)));

export const options = {
  scenarios: {
    exam: {
      executor: 'per-vu-iterations',
      vus: Number(__ENV.VUS || 20000),
      iterations: 1,
      maxDuration: __ENV.MAXDURATION || '15m',
      gracefulStop: '30s',
    },
  },
  discardResponseBodies: false,
};

const baseHeaders = { 'Content-Type': 'application/json', 'X-Tenant-Subdomain': TENANT };

export default function () {
  const idx = (__VU - 1) % CANDIDATES.length;
  const c = CANDIDATES[idx];
  const creds = JSON.stringify({ inviteToken: c.token, email: c.email, examId: EXAM_ID });

  let res = http.post(`${BASE}/api/v1/sessions/verify`, creds, { headers: baseHeaders });
  check(res, { 'verify ok': (r) => r.status >= 200 && r.status < 300 });

  res = http.post(`${BASE}/api/v1/sessions/start`, creds, { headers: baseHeaders });
  check(res, { 'start ok': (r) => r.status >= 200 && r.status < 300 });
  if (res.status < 200 || res.status >= 300) return;

  const started = res.json();
  const sessionId = started.sessionId;
  const authHeaders = Object.assign({}, baseHeaders, { Authorization: `Bearer ${started.token}` });
  let question = started.question;
  let guard = 0;

  while (question && guard < 50) {
    guard++;
    const labels = (question.options || []).map((o) => o.label);
    const selected = labels.length ? [labels[0]] : [];
    const body = JSON.stringify({ questionId: question.id, selectedOptions: selected, timeTakenMs: 1000 });
    res = http.post(`${BASE}/api/v1/sessions/${sessionId}/answers`, body, { headers: authHeaders });
    check(res, { 'answer ok': (r) => r.status >= 200 && r.status < 300 });
    if (res.status < 200 || res.status >= 300) break;
    const out = res.json();
    question = out.submitted ? null : out.question;
  }
}
