"""Unified MotoBuddy QA Suite Runner & Consolidated Report Generator.

Runs Mobile, Website (Playwright), Security, and Performance suites,
and writes consolidated JSON, CSV, and HTML dashboards without exposing secrets.
"""

import argparse
import csv
import datetime as dt
import html
import json
import subprocess
import sys
from pathlib import Path

TESTING_DIR = Path(__file__).resolve().parent
PYTHON = sys.executable


def _run_step(label, cmd, cwd: Path):
    print(f"\n=== RUNNING: {label} ===")
    proc = subprocess.run(cmd, cwd=str(cwd))
    return proc.returncode


def _read_json(path: Path):
    if path.exists():
        return json.loads(path.read_text(encoding="utf-8"))
    return None


def main():
    parser = argparse.ArgumentParser(description="MotoBuddy Unified QA Framework Runner")
    parser.add_argument("--skip-web", action="store_true", help="Skip Playwright website UI tests")
    parser.add_argument("--skip-perf", action="store_true", help="Skip load and performance benchmarks")
    args = parser.parse_args()

    started = dt.datetime.now(dt.timezone.utc)
    codes = {}
    codes["mobile"] = _run_step("Mobile Contract & APK Suite", [PYTHON, "run_mobile_tests.py"], TESTING_DIR / "mobile")
    if not args.skip_web:
        codes["website"] = _run_step("Website Playwright Suite", ["node", "run_website_tests.mjs"], TESTING_DIR / "website")
    codes["security"] = _run_step("Security & OWASP Suite", [PYTHON, "scanners/run_security_suite.py"], TESTING_DIR / "security")
    if not args.skip_perf:
        codes["performance"] = _run_step("Performance Stepped Benchmark", [PYTHON, "scripts/run_performance_suite.py"], TESTING_DIR / "performance")

    ended = dt.datetime.now(dt.timezone.utc)

    summaries = {
        "Mobile": _read_json(TESTING_DIR / "mobile" / "reports" / "mobile_summary.json"),
        "Website": _read_json(TESTING_DIR / "website" / "reports" / "website_summary.json"),
        "Security": _read_json(TESTING_DIR / "security" / "reports" / "security_summary.json"),
        "Performance": _read_json(TESTING_DIR / "performance" / "reports" / "performance_summary.json"),
    }

    rows = []
    for name, s in summaries.items():
        if not s:
            rows.append({
                "category": name,
                "manualCatalogTotal": 300,
                "automatedTotal": 0,
                "executed": 0,
                "passed": 0,
                "failed": 0,
                "blockedOrSkipped": 0,
                "passPercentage": 0.0,
                "durationSeconds": 0.0,
            })
        else:
            rows.append({
                "category": name,
                "manualCatalogTotal": s.get("manualCatalogCases", 300),
                "automatedTotal": s.get("totalAutomatedChecks", 0),
                "executed": s.get("executed", 0),
                "passed": s.get("passed", 0),
                "failed": s.get("failed", 0),
                "blockedOrSkipped": s.get("blockedOrSkipped", 0),
                "passPercentage": s.get("passPercentageOfExecuted", 0.0),
                "durationSeconds": s.get("durationSeconds", 0.0),
            })

    consolidated = {
        "project": "MotoBuddy",
        "timestampUtc": ended.isoformat(),
        "totalDurationSeconds": round((ended - started).total_seconds(), 2),
        "excelWorkbook": "testing/test-cases/Complete_Software_Testing_Suite.xlsx",
        "excelTotalCases": 1200,
        "categories": rows,
        "exitCodes": codes,
    }
    (TESTING_DIR / "CONSOLIDATED_SUMMARY.json").write_text(json.dumps(consolidated, indent=2), encoding="utf-8")

    with (TESTING_DIR / "CONSOLIDATED_SUMMARY.csv").open("w", newline="", encoding="utf-8") as fh:
        writer = csv.DictWriter(fh, fieldnames=list(rows[0].keys()))
        writer.writeheader()
        writer.writerows(rows)

    html_rows = []
    for r in rows:
        html_rows.append(
            f"<tr><td>{html.escape(r['category'])}</td><td>{r['manualCatalogTotal']}</td>"
            f"<td>{r['automatedTotal']}</td><td>{r['executed']}</td><td>{r['passed']}</td>"
            f"<td>{r['failed']}</td><td>{r['blockedOrSkipped']}</td>"
            f"<td>{r['passPercentage']}%</td><td>{r['durationSeconds']}s</td></tr>"
        )
    html_doc = f"""<!doctype html>
<html><head><meta charset="utf-8"><title>MotoBuddy Consolidated QA Report</title>
<style>body{{font-family:system-ui,sans-serif;background:#0f172a;color:#e2e8f0;padding:24px}}
table{{width:100%;border-collapse:collapse;margin-top:16px}}th,td{{border:1px solid #334155;padding:9px 12px;text-align:left}}
th{{background:#1e293b;color:#f97316}}</style></head><body>
<h1>MotoBuddy Consolidated QA Execution Report</h1>
<p>Generated: {consolidated['timestampUtc']} | Total Duration: {consolidated['totalDurationSeconds']}s | Excel Suite: 1,200 test cases (initial baseline Not Executed)</p>
<p><strong>Note:</strong> Automated suites execute real assertions cleanly; manual &amp; physical-device test cases are tracked in Complete_Software_Testing_Suite.xlsx.</p>
<table><thead><tr><th>Category</th><th>Catalog Cases (Excel)</th><th>Automated Checks</th><th>Executed</th><th>Passed</th><th>Failed</th><th>Blocked/Skipped</th><th>Pass % (Executed)</th><th>Duration</th></tr></thead>
<tbody>{''.join(html_rows)}</tbody></table></body></html>"""
    (TESTING_DIR / "CONSOLIDATED_REPORT.html").write_text(html_doc, encoding="utf-8")

    print("\n=== CONSOLIDATED SUMMARY ===")
    for r in rows:
        print(f"{r['category']:12s} | Catalog={r['manualCatalogTotal']} Auto={r['automatedTotal']} Exec={r['executed']} Pass={r['passed']} Fail={r['failed']} Skip={r['blockedOrSkipped']} Rate={r['passPercentage']}%")
    return 0 if all(v == 0 for v in codes.values()) else 1


if __name__ == "__main__":
    raise SystemExit(main())
