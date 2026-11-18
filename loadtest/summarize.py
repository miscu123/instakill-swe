"""
Builds Markdown comparison tables from the Locust CSV results produced by
run_experiments.ps1 (loadtest/results/<label>/u<N>_stats.csv etc.).

    python loadtest/summarize.py sqlite postgres > loadtest/results/summary.md
"""
import csv
import re
import sys
from pathlib import Path

RESULTS = Path(__file__).parent / "results"


def user_counts(label):
    return sorted(int(m.group(1)) for p in (RESULTS / label).glob("u*_stats.csv")
                  if (m := re.match(r"u(\d+)_stats\.csv", p.name)))


def read_stats(label, users):
    with open(RESULTS / label / f"u{users}_stats.csv", newline="", encoding="utf-8") as f:
        return {row["Name"]: row for row in csv.DictReader(f)}


def read_resources(label, users):
    path = RESULTS / label / f"u{users}_resources.csv"
    out = {}
    if not path.exists():
        return out
    with open(path, newline="", encoding="utf-8-sig") as f:
        for row in csv.DictReader(f):
            proc = out.setdefault(row["process"], {"cpu": [], "mem": []})
            proc["cpu"].append(float(row["cpu_percent"]))
            proc["mem"].append(float(row["memory_mb"]))
    return out


def fmt_res(res, proc):
    if proc not in res or not res[proc]["cpu"]:
        return "–"
    cpu = res[proc]["cpu"]
    return f"{sum(cpu) / len(cpu):.1f}% / {max(res[proc]['mem']):.0f} MB"


def aggregate_table(label, db_proc):
    lines = [f"### {label}", "",
             "| Users | Requests | Failures | Fail % | Avg (ms) | Median (ms) | p95 (ms) | Max (ms) | Req/s "
             "| JVM CPU avg / RAM max |" + (" DB CPU avg / RAM max |" if db_proc else ""),
             "|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|" + ("---:|" if db_proc else "")]
    for u in user_counts(label):
        agg = read_stats(label, u)["Aggregated"]
        res = read_resources(label, u)
        reqs, fails = int(agg["Request Count"]), int(agg["Failure Count"])
        row = (f"| {u} | {reqs} | {fails} | {100 * fails / reqs:.1f} | {float(agg['Average Response Time']):.0f} "
               f"| {agg['Median Response Time']} | {agg['95%']} | {float(agg['Max Response Time']):.0f} "
               f"| {float(agg['Requests/s']):.2f} | {fmt_res(res, 'java')} |")
        if db_proc:
            row += f" {fmt_res(res, db_proc)} |"
        lines.append(row)
    return "\n".join(lines)


def endpoint_table(labels, users):
    stats = {label: read_stats(label, users) for label in labels}
    names = [n for n in stats[labels[0]] if n != "Aggregated"]
    header = "| Endpoint | " + " | ".join(f"{l} avg ms (fails)" for l in labels) + " |"
    lines = [f"### Per-endpoint average at {users} users", "", header,
             "|---|" + "---:|" * len(labels)]
    for name in names:
        cells = []
        for label in labels:
            row = stats[label].get(name)
            cells.append(f"{float(row['Average Response Time']):.0f} ({row['Failure Count']})" if row else "–")
        lines.append(f"| `{row['Type'] if row else ''} {name}` | " + " | ".join(cells) + " |")
    return "\n".join(lines)


def main():
    labels = sys.argv[1:] or ["sqlite", "postgres"]
    print("## Aggregated results (60 s per run)\n")
    for label in labels:
        print(aggregate_table(label, "postgres" if label == "postgres" else None))
        print()
    common = sorted(set.intersection(*(set(user_counts(l)) for l in labels)))
    for u in [x for x in (10, 100) if x in common]:
        print(endpoint_table(labels, u))
        print()


if __name__ == "__main__":
    main()
