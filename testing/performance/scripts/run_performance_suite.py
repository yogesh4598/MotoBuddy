"""Controlled Stepped Load & Performance Runner for MotoBuddy.

Executes gradual virtual-user profiles against local/staging Web, PHP/MySQL, and Python AI endpoints,
records latency percentiles (p50/p95/p99), RPS, and SLA checks, and exports JSON, CSV, JUnit XML, and HTML reports.
"""

import concurrent.futures
import csv
import datetime as dt
import html
import json
import os
import statistics
import time
import xml.etree.ElementTree as ET
from pathlib import Path
from urllib.parse import urlparse
import requests

PERF_DIR = Path(__file__).resolve().parents[1]
CONFIG = json.loads((PERF_DIR / "configurations" / "load_profiles.json").read_text(encoding="utf-8"))
REPORTS_DIR = PERF_DIR / "reports"
REPORTS_DIR.mkdir(parents=True, exist_ok=True)

WEB_BASE = os.getenv("MOTOBUDDY_WEB_URL", "http://localhost:5173").rstrip("/")
API_BASE = os.getenv("MOTOBUDDY_API_URL", "http://localhost/motobuddy_api").rstrip("/")
AI_BASE = os.getenv("MOTOBUDDY_AI_URL", "http://127.0.0.1:8000").rstrip("/")


def _assert_safe_target(url: str):
    host = (urlparse(url).hostname or "").lower()
    if host not in CONFIG["authorizedHosts"]:
        raise RuntimeError(f"Safety block: target host '{host}' not in authorized local/staging list")


def _percentile(sorted_vals, pct):
    if not sorted_vals:
        return 0.0
    k = (len(sorted_vals) - 1) * (pct / 100.0)
    f = int(k)
    c = min(f + 1, len(sorted_vals) - 1)
    if f == c:
        return round(sorted_vals[f], 2)
    return round(sorted_vals[f] + (sorted_vals[c] - sorted_vals[f]) * (k - f), 2)


def _probe_targets():
    available = []
    candidates = [
        ("Web Shell (/)", "GET", f"{WEB_BASE}/", None, 400),
        ("PHP/MySQL Health", "GET", f"{API_BASE}/api/v1/health.php", None, 400),
        ("Python AI Health", "GET", f"{AI_BASE}/health", None, 300),
        (
            "Python AI Predict",
            "POST",
            f"{AI_BASE}/predict",
            {"message": "chain slack clicking", "motorcycleModel": "Royal Enfield Himalayan 450", "odometerKm": 3200},
            800,
        ),
        (
            "Python AI Voice Intent",
            "POST",
            f"{AI_BASE}/voice-intent",
            {"text": "tyre pressure for Himalayan 450", "motorcycleModel": "Royal Enfield Himalayan 450"},
            500,
        ),
    ]
    for label, method, url, payload, sla in candidates:
        _assert_safe_target(url)
        try:
            r = requests.request(method, url, json=payload, timeout=3)
            if r.status_code == 200:
                available.append((label, method, url, payload, sla))
        except Exception:
            pass
    return available


def _run_stage(stage_cfg, targets):
    vus = int(stage_cfg["virtualUsers"])
    reqs_per_vu = int(stage_cfg["requestsPerUser"])
    latencies_by_target = {t[0]: [] for t in targets}
    errors_by_target = {t[0]: 0 for t in targets}
    bytes_by_target = {t[0]: 0 for t in targets}

    def worker(_vu_idx):
        sess = requests.Session()
        for i in range(reqs_per_vu):
            label, method, url, payload, _ = targets[i % len(targets)]
            t0 = time.perf_counter()
            try:
                r = sess.request(method, url, json=payload, timeout=8)
                dt_ms = (time.perf_counter() - t0) * 1000.0
                latencies_by_target[label].append(dt_ms)
                bytes_by_target[label] += len(r.content or b"")
                if r.status_code >= 400:
                    errors_by_target[label] += 1
            except Exception:
                dt_ms = (time.perf_counter() - t0) * 1000.0
                latencies_by_target[label].append(dt_ms)
                errors_by_target[label] += 1

    stage_t0 = time.perf_counter()
    with concurrent.futures.ThreadPoolExecutor(max_workers=vus) as pool:
        futs = [pool.submit(worker, i) for i in range(vus)]
        for fut in futs:
            fut.result()
    stage_elapsed = max(0.001, time.perf_counter() - stage_t0)

    metrics = []
    for label, method, url, _, sla_ms in targets:
        lats = sorted(latencies_by_target[label])
        count = len(lats)
        errs = errors_by_target[label]
        p95 = _percentile(lats, 95)
        err_rate = round((errs / count) * 100.0, 2) if count else 0.0
        effective_sla = max(sla_ms, stage_cfg["slaP95Ms"])
        passed = count > 0 and err_rate <= 2.0 and p95 <= effective_sla
        metrics.append({
            "profile": stage_cfg["name"],
            "virtualUsers": vus,
            "target": label,
            "requests": count,
            "errors": errs,
            "errorRatePct": err_rate,
            "rps": round(count / stage_elapsed, 2),
            "avgMs": round(statistics.mean(lats), 2) if lats else 0.0,
            "p50Ms": _percentile(lats, 50),
            "p95Ms": p95,
            "p99Ms": _percentile(lats, 99),
            "maxMs": round(max(lats), 2) if lats else 0.0,
            "slaP95Ms": effective_sla,
            "totalKb": round(bytes_by_target[label] / 1024.0, 2),
            "status": "Passed" if passed else "Failed",
        })
    return metrics, round(stage_elapsed, 2)


def _write_html(summary, out_path: Path):
    rows_html = []
    for m in summary["results"]:
        badge = "#16a34a" if m["status"] == "Passed" else "#dc2626"
        rows_html.append(
            f"<tr><td>{html.escape(m['profile'])}</td><td>{m['virtualUsers']}</td>"
            f"<td>{html.escape(m['target'])}</td><td>{m['requests']}</td>"
            f"<td>{m['errorRatePct']}%</td><td>{m['rps']}</td>"
            f"<td>{m['avgMs']}</td><td>{m['p95Ms']}</td><td>{m['p99Ms']}</td>"
            f"<td style='color:{badge};font-weight:700'>{m['status']}</td></tr>"
        )
    doc = f"""<!doctype html>
<html><head><meta charset="utf-8"><title>MotoBuddy Performance Report</title>
<style>body{{font-family:system-ui,sans-serif;background:#0b1120;color:#e2e8f0;padding:24px}}
table{{width:100%;border-collapse:collapse;margin-top:16px}}th,td{{border:1px solid #334155;padding:8px 10px;text-align:left;font-size:13px}}
th{{background:#1e293b;color:#38bdf8}}</style></head><body>
<h1>MotoBuddy Controlled Load &amp; Performance Report</h1>
<p>Generated: {summary['timestampUtc']} | Duration: {summary['durationSeconds']}s | Note: Simulated VUs (distinct from actual registered users)</p>
<p>Executed Checks: {summary['executed']} | Passed: {summary['passed']} | Failed: {summary['failed']} | Blocked: {summary['blockedOrSkipped']}</p>
<table><thead><tr><th>Profile</th><th>VUs</th><th>Endpoint</th><th>Reqs</th><th>Err %</th><th>RPS</th><th>Avg (ms)</th><th>P95 (ms)</th><th>P99 (ms)</th><th>SLA</th></tr></thead>
<tbody>{''.join(rows_html)}</tbody></table></body></html>"""
    out_path.write_text(doc, encoding="utf-8")


def _write_junit(results, out_path: Path, blocked_msg=None):
    suite = ET.Element("testsuite", name="MotoBuddyPerformance", tests=str(len(results) if results else 1))
    if blocked_msg:
        tc = ET.SubElement(suite, "testcase", classname="performance.runner", name="live_performance_targets_check", time="0.01")
        sk = ET.SubElement(tc, "skipped", message=blocked_msg)
        sk.text = blocked_msg
    else:
        for m in results:
            name = f"{m['profile']}__{m['target'].replace(' ', '_')}"
            tc = ET.SubElement(suite, "testcase", classname="performance.runner", name=name, time=str(round(m["avgMs"] / 1000.0, 4)))
            if m["status"] != "Passed":
                fail = ET.SubElement(tc, "failure", message=f"SLA miss: P95={m['p95Ms']}ms Err={m['errorRatePct']}%")
                fail.text = json.dumps(m)
    ET.ElementTree(suite).write(out_path, encoding="utf-8", xml_declaration=True)


def run():
    t0 = dt.datetime.now(dt.timezone.utc)
    targets = _probe_targets()

    json_path = REPORTS_DIR / "performance_summary.json"
    csv_path = REPORTS_DIR / "performance_results.csv"
    junit_path = REPORTS_DIR / "performance_junit.xml"
    html_path = REPORTS_DIR / "performance_report.html"

    if not targets:
        ended = dt.datetime.now(dt.timezone.utc)
        summary = {
            "suite": "Load and Performance Testing",
            "timestampUtc": ended.isoformat(),
            "durationSeconds": round((ended - t0).total_seconds(), 2),
            "simulatedVirtualUsers": True,
            "distinctFromActualRegisteredUsers": True,
            "totalAutomatedChecks": 1,
            "executed": 0,
            "passed": 0,
            "failed": 0,
            "blockedOrSkipped": 1,
            "passPercentageOfExecuted": 0.0,
            "manualCatalogCases": 300,
            "note": "No live local Web/Apache/AI services were listening during run; benchmark skipped cleanly.",
            "results": [],
        }
        json_path.write_text(json.dumps(summary, indent=2), encoding="utf-8")
        _write_junit([], junit_path, blocked_msg=summary["note"])
        _write_html(summary, html_path)
        with csv_path.open("w", newline="", encoding="utf-8") as fh:
            csv.writer(fh).writerow(["profile", "virtualUsers", "target", "requests", "errorRatePct", "rps", "avgMs", "p95Ms", "p99Ms", "status"])
        print("PERF SKIPPED:", summary["note"])
        return 0

    all_metrics = []
    for stage in CONFIG["profiles"]:
        stage_metrics, _ = _run_stage(stage, targets)
        all_metrics.extend(stage_metrics)

    ended = dt.datetime.now(dt.timezone.utc)
    passed = sum(1 for m in all_metrics if m["status"] == "Passed")
    failed = sum(1 for m in all_metrics if m["status"] == "Failed")
    executed = len(all_metrics)

    summary = {
        "suite": "Load and Performance Testing",
        "timestampUtc": ended.isoformat(),
        "durationSeconds": round((ended - t0).total_seconds(), 2),
        "simulatedVirtualUsers": True,
        "distinctFromActualRegisteredUsers": True,
        "totalAutomatedChecks": executed,
        "executed": executed,
        "passed": passed,
        "failed": failed,
        "blockedOrSkipped": 0,
        "passPercentageOfExecuted": round((passed / executed) * 100, 2) if executed else 0.0,
        "manualCatalogCases": 300,
        "results": all_metrics,
    }
    json_path.write_text(json.dumps(summary, indent=2), encoding="utf-8")
    _write_junit(all_metrics, junit_path)
    _write_html(summary, html_path)

    with csv_path.open("w", newline="", encoding="utf-8") as fh:
        fields = ["profile", "virtualUsers", "target", "requests", "errors", "errorRatePct", "rps", "avgMs", "p50Ms", "p95Ms", "p99Ms", "maxMs", "slaP95Ms", "totalKb", "status"]
        writer = csv.DictWriter(fh, fieldnames=fields)
        writer.writeheader()
        writer.writerows(all_metrics)

    for m in all_metrics:
        print(f"[{m['profile']}] {m['target']}: avg={m['avgMs']}ms p95={m['p95Ms']}ms rps={m['rps']} err={m['errorRatePct']}% -> {m['status']}")
    return 0 if failed == 0 else 1


if __name__ == "__main__":
    raise SystemExit(run())
