import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  scenarios: {
    transferencias: {
      executor: 'constant-arrival-rate',
      rate: 7,
      timeUnit: '1s',
      duration: '1m',
      preAllocatedVUs: 20,
      maxVUs: 80
    }
  },
  thresholds: {
    http_req_failed: ['rate<0.05'],
    http_req_duration: ['p(95)<800']
  }
};

const baseUrl = __ENV.BASE_URL || 'http://localhost:8080';
const jwt = __ENV.JWT || '';

function uuidv4() {
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, function (c) {
    const r = Math.random() * 16 | 0;
    const v = c === 'x' ? r : (r & 0x3 | 0x8);
    return v.toString(16);
  });
}

export default function () {
  const payload = JSON.stringify({
    cuentaOrigen: '1002003001',
    cuentaDestino: '1002003003',
    bancoDestino: '001',
    documentoTitularDestino: '22222222',
    valor: 10000,
    descripcion: 'Carga k6'
  });

  const headers = {
    'Content-Type': 'application/json',
    'Idempotency-Key': uuidv4(),
    'Authorization': `Bearer ${jwt}`
  };

  const response = http.post(`${baseUrl}/transferencias`, payload, { headers });
  check(response, {
    'status 201 or 202': (r) => r.status === 201 || r.status === 202
  });
  sleep(0.1);
}
