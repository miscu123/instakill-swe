## Aggregated results (60 s per run)

### sqlite

| Users | Requests | Failures | Fail % | Avg (ms) | Median (ms) | p95 (ms) | Max (ms) | Req/s | JVM CPU avg / RAM max |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 | 25 | 0 | 0.0 | 34 | 36 | 58 | 93 | 0.46 | 0.4% / 2008 MB |
| 2 | 47 | 0 | 0.0 | 31 | 26 | 110 | 128 | 0.81 | 0.5% / 2012 MB |
| 5 | 131 | 0 | 0.0 | 30 | 14 | 110 | 186 | 2.21 | 0.9% / 2021 MB |
| 10 | 247 | 0 | 0.0 | 56 | 23 | 170 | 693 | 4.23 | 12.6% / 2419 MB |
| 25 | 585 | 2 | 0.3 | 42 | 22 | 130 | 446 | 10.01 | 3.7% / 2354 MB |
| 50 | 1196 | 9 | 0.8 | 115 | 27 | 370 | 2571 | 20.50 | 7.9% / 2341 MB |
| 100 | 2381 | 41 | 1.7 | 166 | 85 | 650 | 2173 | 40.74 | 14.6% / 2364 MB |

### postgres

| Users | Requests | Failures | Fail % | Avg (ms) | Median (ms) | p95 (ms) | Max (ms) | Req/s | JVM CPU avg / RAM max | DB CPU avg / RAM max |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 | 27 | 0 | 0.0 | 45 | 33 | 82 | 278 | 0.47 | 0.5% / 2390 MB | 0.0% / 374 MB |
| 2 | 56 | 0 | 0.0 | 44 | 32 | 76 | 331 | 0.96 | 0.7% / 2393 MB | 0.2% / 357 MB |
| 5 | 123 | 0 | 0.0 | 37 | 24 | 75 | 284 | 2.13 | 0.9% / 2390 MB | 0.3% / 435 MB |
| 10 | 254 | 0 | 0.0 | 36 | 24 | 76 | 323 | 4.34 | 1.4% / 1947 MB | 0.6% / 521 MB |
| 25 | 614 | 0 | 0.0 | 36 | 21 | 74 | 354 | 10.54 | 2.9% / 1912 MB | 1.3% / 712 MB |
| 50 | 1229 | 0 | 0.0 | 43 | 16 | 110 | 563 | 20.81 | 5.5% / 1914 MB | 2.8% / 944 MB |
| 100 | 2484 | 0 | 0.0 | 91 | 13 | 640 | 2217 | 42.49 | 10.4% / 1927 MB | 4.6% / 962 MB |

### Per-endpoint average at 10 users

| Endpoint | sqlite avg ms (fails) | postgres avg ms (fails) |
|---|---:|---:|
| `GET /api/analytics/me` | 180 (0) | 64 (0) |
| `POST /api/auth/login` | 100 (0) | 292 (0) |
| `GET /api/feed [for commenting]` | 18 (0) | 23 (0) |
| `GET /api/feed [for liking]` | 27 (0) | 22 (0) |
| `GET /api/feed [for viewing]` | 18 (0) | 27 (0) |
| `GET /api/feed [paginated]` | 17 (0) | 24 (0) |
| `GET /api/feed [sort=hot]` | 42 (0) | 23 (0) |
| `GET /api/feed [sort=new]` | 29 (0) | 22 (0) |
| `GET /api/feed [sort=top]` | 24 (0) | 18 (0) |
| `POST /api/posts [create]` | 23 (0) | 17 (0) |
| `GET /api/posts/:id [get]` | 6 (0) | 7 (0) |
| `POST /api/posts/:id/comments` | 22 (0) | 18 (0) |
| `POST /api/posts/:id/likes/toggle` | 54 (0) | 11 (0) |

### Per-endpoint average at 100 users

| Endpoint | sqlite avg ms (fails) | postgres avg ms (fails) |
|---|---:|---:|
| `GET /api/analytics/me` | 198 (0) | 79 (0) |
| `POST /api/auth/login` | 271 (0) | 818 (0) |
| `GET /api/feed [for commenting]` | 205 (0) | 63 (0) |
| `GET /api/feed [for liking]` | 240 (0) | 81 (0) |
| `GET /api/feed [for viewing]` | 188 (0) | 84 (0) |
| `GET /api/feed [paginated]` | 172 (0) | 94 (0) |
| `GET /api/feed [sort=hot]` | 168 (0) | 79 (0) |
| `GET /api/feed [sort=new]` | 181 (0) | 80 (0) |
| `GET /api/feed [sort=top]` | 213 (0) | 60 (0) |
| `POST /api/posts [create]` | 126 (11) | 30 (0) |
| `GET /api/posts/:id [get]` | 30 (0) | 21 (0) |
| `POST /api/posts/:id/comments` | 61 (11) | 13 (0) |
| `POST /api/posts/:id/likes/toggle` | 53 (19) | 12 (0) |

