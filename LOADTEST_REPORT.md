# Week 6 – Load Testing Instakill with Locust

Repository: https://github.com/miscu123/instakill-swe

## Setup

| | |
|---|---|
| Machine | Intel Core i5-11320H (4 cores / 8 threads), 16 GB RAM, Windows 11 |
| Backend | Spring Boot 3.3.2 on Java 21, Tomcat (200 threads), HikariCP (10 connections), port 8081 |
| SQLite | `sqlite-jdbc 3.46.1`, file `backend/instakill.db` (default profile) |
| PostgreSQL | 17.8, default config (`max_connections=100`, `shared_buffers=128MB`), `postgres` Spring profile |
| Data set | Same in both databases: ~10 000 users, ~150 000 posts (`populate_db.py`) |
| Load | `locustfile.py` from the assignment, `wait_time = between(1, 5)`, users log in as alice/bob |

Each user count (1, 2, 5, 10, 25, 50, 100) was run **headless for 60 s** with
`loadtest/run_experiments.ps1`. Before every run `loadtest/reset_db.py` deleted the
comments, likes and posts created by the previous run, so all runs start from the same data.
CPU and memory of the JVM and PostgreSQL processes were sampled every 2 s
(`loadtest/monitor.ps1`; CPU is a percentage of the whole 8-thread machine).
In addition, one web-UI run per database stepped the load 1 → 2 → 5 → 10 → 25 → 50 → 100
users (40 s per step, `loadtest/step_shape.py`) for the screenshots below.

## Results

### SQLite

| Users | Requests | Failures | Avg (ms) | Median (ms) | p95 (ms) | Max (ms) | Req/s | JVM CPU |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 | 25 | 0 | 34 | 36 | 58 | 93 | 0.46 | 0.4% |
| 2 | 47 | 0 | 31 | 26 | 110 | 128 | 0.81 | 0.5% |
| 5 | 131 | 0 | 30 | 14 | 110 | 186 | 2.21 | 0.9% |
| 10 | 247 | 0 | 56 | 23 | 170 | 693 | 4.23 | 12.6%* |
| 25 | 585 | **2** (0.3%) | 42 | 22 | 130 | 446 | 10.01 | 3.7% |
| 50 | 1196 | **9** (0.8%) | 115 | 27 | 370 | 2571 | 20.50 | 7.9% |
| 100 | 2381 | **41** (1.7%) | 166 | 85 | 650 | 2173 | 40.74 | 14.6% |

\* one-off spike (JIT/GC warm-up), not reproduced at 25 users.

### PostgreSQL

| Users | Requests | Failures | Avg (ms) | Median (ms) | p95 (ms) | Max (ms) | Req/s | JVM CPU | PostgreSQL CPU / RAM |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 | 27 | 0 | 45 | 33 | 82 | 278 | 0.47 | 0.5% | 0.0% / 374 MB |
| 2 | 56 | 0 | 44 | 32 | 76 | 331 | 0.96 | 0.7% | 0.2% / 357 MB |
| 5 | 123 | 0 | 37 | 24 | 75 | 284 | 2.13 | 0.9% | 0.3% / 435 MB |
| 10 | 254 | 0 | 36 | 24 | 76 | 323 | 4.34 | 1.4% | 0.6% / 521 MB |
| 25 | 614 | 0 | 36 | 21 | 74 | 354 | 10.54 | 2.9% | 1.3% / 712 MB |
| 50 | 1229 | 0 | 43 | 16 | 110 | 563 | 20.81 | 5.5% | 2.8% / 944 MB |
| 100 | 2484 | 0 | 91 | 13 | 640 | 2217 | 42.49 | 10.4% | 4.6% / 962 MB |

### Per-endpoint average response time at 100 users

| Endpoint | SQLite avg ms (failures) | PostgreSQL avg ms (failures) |
|---|---:|---:|
| `GET /api/analytics/me` | 198 (0) | 79 (0) |
| `POST /api/auth/login` | 271 (0) | 818 (0) |
| `GET /api/feed [sort=new]` | 181 (0) | 80 (0) |
| `GET /api/feed [sort=hot]` | 168 (0) | 79 (0) |
| `GET /api/feed [sort=top]` | 213 (0) | 60 (0) |
| `GET /api/posts/:id` | 30 (0) | 21 (0) |
| `POST /api/posts` | 126 (**11**) | 30 (0) |
| `POST /api/posts/:id/comments` | 61 (**11**) | 13 (0) |
| `POST /api/posts/:id/likes/toggle` | 53 (**19**) | 12 (0) |

Full tables (all user counts, every endpoint): `loadtest/results/summary.md`; raw Locust CSVs in
`loadtest/results/{sqlite,postgres}/`.

### Screenshots (stepped run 1 → 100 users)

| Stepped run (≈5 min) | Requests | Failures | Avg (ms) | Median (ms) | p95 (ms) |
|---|---:|---:|---:|---:|---:|
| SQLite | 4117 | **49** (1%) | 107 | 28 | 410 |
| PostgreSQL | 4357 | **0** | 53 | 13 | 91 |

In the SQLite charts, the red failures line appears from the 50-user step, and p95 jumps to
about 1.3 s at 100 users. In the PostgreSQL charts, failures stay at 0 throughout. The only
spike (p95 ≈ 1.7 s) is the 100-user step itself, when 50 new users log in at once (bcrypt).
After that, response times settle back to ~13 ms median and ~70 ms p95 at 100 users.

SQLite – Statistics
![SQLite statistics](loadtest/screenshots/sqlite_statistics.png)

SQLite – Charts
![SQLite charts](loadtest/screenshots/sqlite_charts.png)

SQLite – Failures
![SQLite failures](loadtest/screenshots/sqlite_failures.png)

PostgreSQL – Statistics
![PostgreSQL statistics](loadtest/screenshots/postgres_statistics.png)

PostgreSQL – Charts
![PostgreSQL charts](loadtest/screenshots/postgres_charts.png)

## Analysis

### How performance scales with concurrent users

* **1–5 users:** both databases answer almost everything in 15–35 ms (median) with no failures.
  Throughput grows linearly with the number of users (≈0.45 req/s per user, which is just
  the `between(1, 5)` think time). The server is mostly idle.
* **SQLite – degradation starts at 10 users, failures start at 25 users.** At 10 users the
  average already doubles (30 → 56 ms) and the max jumps to ~700 ms. From **25 users** the
  first requests fail, and the failure rate grows with load (0.3% → 0.8% → 1.7%). At 50–100
  users p95 rises to 370–650 ms and single requests take more than 2 s. The Charts page shows
  the 95th percentile spiking above 1.2 s right after the step to 100 users.
* **PostgreSQL – no failures at any load tested (0 of ~4 800 requests).** Average and p95
  stay flat (~36–43 ms, p95 ≈ 75–110 ms) all the way to 50 users. At 100 users the
  median is still 13 ms. The higher average and p95 come almost entirely from the burst of 100
  logins during the ramp-up (see below).
* Throughput was the same for both (~42 req/s at 100 users) because Locust's think
  time, not the server, limits it. The server never saturated: the JVM used ≤15% of the CPU
  and PostgreSQL ≤5%. So the SQLite failures are not caused by a lack of hardware.

### Why SQLite fails and PostgreSQL does not

* **Every SQLite failure is a write** (create post, comment, like toggle). The backend log
  shows `[SQLITE_BUSY] The database file is locked (database is locked)` for each one, and all
  reads succeed. SQLite has **one lock for the whole database file**: only one connection
  can write at a time. Hikari opens 10 connections and Tomcat serves up to 200 requests in
  parallel. When several write transactions overlap (e.g. `toggleLike` does
  select + insert/delete + count + update of `posts` in one transaction), the others wait on
  the lock, hit the busy timeout, and fail with HTTP 500. More users means more overlapping
  writes, so the failure rate climbs with load.
* Readers are also slowed down. SQLite runs in the default rollback-journal mode (not WAL), so
  readers are blocked while a writer commits. That is why feed reads go from ~20 ms
  (10 users) to ~200 ms (100 users) on SQLite but only to ~80 ms on PostgreSQL.
* **PostgreSQL uses MVCC and row-level locks.** Readers never block writers and writers
  never block readers. Two transactions only wait for each other if they update the *same
  row*, and even then they queue instead of failing. Write endpoints are 4–5× faster on
  PostgreSQL at 100 users (likes 53 → 12 ms, comments 61 → 13 ms) and never fail.
* **Analytics is ~2.5× faster on PostgreSQL** (198 → 79 ms). `/api/analytics/me` computes
  `PERCENT_RANK()` over all ~10 000 authors (a full scan of 150 000 posts) on every request.
  PostgreSQL's executor is better at this kind of large aggregate plus window function
  (hash aggregation, parallel-capable scans), most likely because it was built for
  analytical queries over many rows.
* PostgreSQL costs more at low load: at 1–2 users its average is ~10 ms higher than SQLite.
  SQLite runs inside the JVM process (no network round trip), while PostgreSQL goes through
  TCP and a separate server process. That fixed per-query cost doesn't matter once
  concurrency increases. PostgreSQL also uses more memory: ~1 GB for its processes at
  100 users, compared to zero for embedded SQLite.

### Bottlenecks found that apply to both databases

* **Login (bcrypt).** `POST /api/auth/login` is the slowest endpoint (270–820 ms at 100 users)
  on both databases. BCrypt is deliberately CPU-expensive, and the 100-user test starts 20 users
  per second, all logging in at the same moment, on a machine that also runs Locust itself.
  This is CPU contention, not database work, so it varies a lot between runs. It is the main
  reason the PostgreSQL average and p95 at 100 users are higher than at 50.
* **N+1 queries in the feed.** For each of the 10 posts on a page, the controller loads the
  author (`userService.getById`) and checks whether the user liked it (`hasUserLiked`). That is
  about 21 queries per feed request, and feed calls are most of the traffic. Batch loading
  (`WHERE id IN (...)`) would cut this to 3 queries.
* **Feed sort parameters.** The `sort=hot` and `sort=top` values in the locustfile are not
  recognised by `FeedSort.from` (it only knows `new` and `trending`). They fall back to `NEW`,
  so in practice all feed variants in this test run the same query.
* **Analytics** recomputes a global ranking per request. Caching it (or using a materialised
  view refreshed periodically) would make it O(1).

### Conclusion

SQLite is fast for a single user and fine for read-mostly loads, but its single-writer lock
becomes the limit at about **25 concurrent users**, where writes start failing with
`SQLITE_BUSY`. PostgreSQL handled **100 concurrent users with zero failures** and much lower
latency for writes, feed reads and analytics. It costs slightly more per query at very low
load and uses more memory. For a multi-user web application like Instakill, PostgreSQL is
the right choice.

## Limitations

* Locust, the backend and PostgreSQL all ran on the same laptop, so they competed for CPU.
  The bcrypt-heavy login burst is the clearest example.
* Runs are 60 s each with a 1–5 s think time, so the number of requests at 1–5 users is small
  (25–130), and those numbers are noisy.
* Every created post triggers an `@Async` notification to ntfy.sh (`PostNotificationService`).
  Outbound access was blocked during the tests, so these calls timed out in the background (same in
  both runs). They do not block the HTTP response, but they keep async executor threads busy.
* "JVM" memory includes all `java` processes on the machine (including the Gradle daemon that
  launched `bootRun`), so it is an upper bound.

## Changes made to the project

* `locustfile.py` – the assignment's Locust script (run with `--host http://localhost:8081`).
* `AnalyticsService` – fixed an HTTP 500 on `/api/analytics/me` for users with no posts
  (`queryForObject` on an empty ranking result). Made the weekly grouping SQL work on both
  SQLite (`strftime`) and PostgreSQL (`to_char`).
* `build.gradle.kts` – added `junit-platform-launcher` (needed by the Gradle 9 wrapper; all 16
  backend tests pass).
* PostgreSQL support: `org.postgresql:postgresql` dependency and
  `application-postgres.yaml` (start with `--spring.profiles.active=postgres`).
* `populate_db.py` – now supports `--db sqlite|postgres`. It uses `psycopg2` `execute_values`
  for bulk inserts, stores timestamps as `timestamptz`, and creates alice/bob if they are missing.
* `loadtest/` – experiment runner, resource monitor, DB reset, stepped-load driver,
  results summariser, raw results and screenshots.

## How to reproduce

```powershell
pip install locust psycopg2-binary faker bcrypt

# SQLite
cd backend; .\gradlew.bat bootRun                 # terminal 1
.\loadtest\run_experiments.ps1 -Label sqlite -ResetCommand "python loadtest/reset_db.py sqlite"

# PostgreSQL (database instakill / user instakill / password instakill_password on :5432)
cd backend; .\gradlew.bat bootRun --args="--spring.profiles.active=postgres"   # terminal 1
python populate_db.py --db postgres
.\loadtest\run_experiments.ps1 -Label postgres -ResetCommand "python loadtest/reset_db.py postgres"

python loadtest/summarize.py sqlite postgres > loadtest/results/summary.md

# Web UI + stepped load for screenshots
locust -f locustfile.py --host http://localhost:8081      # then open http://localhost:8089
python loadtest/step_shape.py --stop
```
