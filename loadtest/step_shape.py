"""
Drives a stepped load test (1 -> 2 -> 5 -> 10 -> 25 -> 50 -> 100 users) through
the Locust web UI's /swarm endpoint, so the Charts page shows how response
times and failures change as the load increases.

1. Start Locust with the web UI:
       locust -f locustfile.py --host http://localhost:8081 --web-host 127.0.0.1
2. In another terminal:
       python loadtest/step_shape.py [--step-seconds 40] [--web http://127.0.0.1:8089]

The test keeps running after the last step finishes, so screenshots of the
Statistics and Charts pages can be taken; stop it from the UI afterwards.
"""
import argparse
import time
import urllib.parse
import urllib.request

STEPS = [1, 2, 5, 10, 25, 50, 100]


def swarm(web, host, users):
    data = urllib.parse.urlencode({
        "user_count": users,
        "spawn_rate": max(1, users // 5),
        "host": host,
    }).encode()
    with urllib.request.urlopen(f"{web}/swarm", data=data) as resp:
        print(f"{time.strftime('%H:%M:%S')} -> {users} users ({resp.status})", flush=True)


def stop(web):
    with urllib.request.urlopen(urllib.request.Request(f"{web}/stop", method="POST")) as resp:
        print(f"{time.strftime('%H:%M:%S')} -> stopped ({resp.status})", flush=True)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--web", default="http://127.0.0.1:8089")
    parser.add_argument("--host", default="http://localhost:8081")
    parser.add_argument("--step-seconds", type=int, default=40)
    parser.add_argument("--stop", action="store_true", help="stop the test after the last step")
    args = parser.parse_args()

    for users in STEPS:
        swarm(args.web, args.host, users)
        time.sleep(args.step_seconds)
    if args.stop:
        stop(args.web)


if __name__ == "__main__":
    main()
