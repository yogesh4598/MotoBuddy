"""Runner for MotoBuddy Mobile Testing Suite (Gradle Bridge + Contract + Appium E2E).

Outputs JSON, CSV, JUnit XML, and HTML reports in testing/mobile/reports/.
"""

import csv
import datetime as dt
import json
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

MOBILE_DIR = Path(__file__).resolve().parent
TESTING_DIR = MOBILE_DIR.parent
REPORTS_DIR = MOBILE_DIR / "reports"
REPORTS_DIR.mkdir(parents=True, exist_ok=True)


def run():
    started = dt.datetime.now(dt.timezone.utc)
    junit_path = REPORTS_DIR / "mobile_junit.xml"
    html_path = REPORTS_DIR / "mobile_report.html"
    json_path = REPORTS_DIR / "mobile_summary.json"
    csv_path = REPORTS_DIR / "mobile_results.csv"

    cmd = [
        sys.executable,
        "-m",
        "pytest",
        str(MOBILE_DIR / "tests"),
        f"--junitxml={junit_path}",
        f"--html={html_path}",
        "--self-contained-html",
        "-v",
    ]
    env = dict(**__import__("os").environ)
    env["PYTHONPATH"] = str(MOBILE_DIR)
    proc = subprocess.run(cmd, cwd=str(MOBILE_DIR), env=env, capture_output=True, text=True)
    ended = dt.datetime.now(dt.timezone.utc)
    duration_s = round((ended - started).total_seconds(), 2)

    cases = []
    if junit_path.exists():
        root = ET.fromstring(junit_path.read_text(encoding="utf-8"))
        for tc in root.iter("testcase"):
            status = "Passed"
            msg = ""
            if tc.find("failure") is not None:
                status = "Failed"
                msg = (tc.find("failure").attrib.get("message") or "").strip()
            elif tc.find("error") is not None:
                status = "Failed"
                msg = (tc.find("error").attrib.get("message") or "").strip()
            elif tc.find("skipped") is not None:
                status = "Blocked"
                msg = (tc.find("skipped").attrib.get("message") or "").strip()
            cases.append({
                "name": tc.attrib.get("name", ""),
                "classname": tc.attrib.get("classname", ""),
                "timeSeconds": tc.attrib.get("time", "0"),
                "status": status,
                "message": msg,
                "executionType": "Automated",
            })

    total = len(cases)
    passed = sum(1 for c in cases if c["status"] == "Passed")
    failed = sum(1 for c in cases if c["status"] == "Failed")
    blocked = sum(1 for c in cases if c["status"] == "Blocked")
    executed = passed + failed
    pass_pct = round((passed / executed) * 100, 2) if executed > 0 else 0.0

    summary = {
        "suite": "Mobile Application Automation",
        "timestampUtc": ended.isoformat(),
        "durationSeconds": duration_s,
        "totalAutomatedChecks": total,
        "executed": executed,
        "passed": passed,
        "failed": failed,
        "blockedOrSkipped": blocked,
        "passPercentageOfExecuted": pass_pct,
        "manualCatalogCases": 300,
        "exitCode": proc.returncode,
        "cases": cases,
    }
    json_path.write_text(json.dumps(summary, indent=2), encoding="utf-8")

    with csv_path.open("w", newline="", encoding="utf-8") as fh:
        writer = csv.DictWriter(fh, fieldnames=["name", "classname", "status", "timeSeconds", "executionType", "message"])
        writer.writeheader()
        writer.writerows(cases)

    print(proc.stdout)
    if proc.stderr:
        print(proc.stderr, file=sys.stderr)
    return 0 if failed == 0 else 1


if __name__ == "__main__":
    raise SystemExit(run())
