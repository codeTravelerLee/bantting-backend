// k6 부하 테스트 (TS-06): 동시 500명이 피드·상세·지도를 봄.
// 실행: k6 run -e BASE_URL=https://qa.bantting.example -e EMAIL_PREFIX=load -e PASSWORD=... load/feed.js
// 사전 준비: qa 테스트 학교(test.bantting.kr)에 load1~load500 계정 생성 (docs/runbooks/load-test.md)
import http from 'k6/http'
import { check, sleep } from 'k6'

const BASE = __ENV.BASE_URL
export const options = {
  scenarios: {
    browse: { executor: 'ramping-vus', stages: [
      { duration: '2m', target: 100 }, { duration: '3m', target: 500 }, { duration: '5m', target: 500 }, { duration: '1m', target: 0 },
    ] },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    'http_req_duration{name:feed}': ['p(95)<300'],
    'http_req_duration{name:detail}': ['p(95)<300'],
    'http_req_duration{name:map}': ['p(95)<500'],
  },
}

function login() {
  // 쿠키 jar는 VU마다 따로라서 세션·XSRF-TOKEN이 VU 단위로 유지됨
  http.get(`${BASE}/api/v1/terms`)
  const xsrf = http.cookieJar().cookiesForURL(BASE)['XSRF-TOKEN']?.[0]
  const res = http.post(`${BASE}/api/v1/auth/login`, JSON.stringify({
    email: `${__ENV.EMAIL_PREFIX}${__VU}@test.bantting.kr`, password: __ENV.PASSWORD, rememberMe: false,
  }), { headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(xsrf ?? '') } })
  check(res, { 'login 200': (r) => r.status === 200 })
}

export default function () {
  if (__ITER === 0) login()
  const feed = http.get(`${BASE}/api/v1/posts?size=20`, { tags: { name: 'feed' } })
  check(feed, { 'feed 200': (r) => r.status === 200 })
  const items = feed.status === 200 ? feed.json('items') : []
  if (items.length > 0) {
    const post = items[Math.floor(Math.random() * items.length)]
    check(http.get(`${BASE}/api/v1/posts/${post.id}`, { tags: { name: 'detail' } }), { 'detail 200': (r) => r.status === 200 })
  }
  const map = http.get(`${BASE}/api/v1/posts/map?south=37.28&north=37.30&west=126.96&east=126.99`, { tags: { name: 'map' } })
  check(map, { 'map 200': (r) => r.status === 200 })
  sleep(1 + Math.random() * 2)
}
