"""Security & Vulnerability Suite Runner for MotoBuddy.

Executes Bandit SAST + Static/Active OWASP API security pytest suite and inspects HTTP security headers,
generating JSON, CSV, JUnit XML, and HTML reports in testing/security/reports/.
"""

import csv
import datetime as dt
import json
import os
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path
import requests

SECURITY_DIR = Path(__file__).resolve().parents[1]
PROJECT_ROOT = SECURITY_DIR.parent.parent
REPORTS_DIR = SECURITY_DIR / "reports"
REPORTS_DIR.mkdir(parents=True, exist_ok=True)


def collect_static_and_header_findings():
    findings = []

    bandit_path = REPORTS_DIR / "bandit_report.json"
    if bandit_path.exists():
        bdata = json.loads(bandit_path.read_text(encoding="utf-8"))
        for item in bdata.get("results", []):
            findings.append({
                "source": "Bandit SAST",
                "severity": item.get("issue_severity", "LOW"),
                "confidence": item.get("issue_confidence", "MEDIUM"),
                "title": f"{item.get('test_id')}: {item.get('issue_text')}",
                "location": f"{item.get('filename')}:{item.get('line_number')}",
                "recommendation": "Review highlighted Python line and verify sanitized local/trusted inputs.",
            })

    # Inspect Android cleartext flag for LAN dev vs production release
    manifest = PROJECT_ROOT / "app" / "src" / "main" / "AndroidManifest.xml"
    if manifest.exists() and 'usesCleartextTraffic="true"' in manifest.read_text(encoding="utf-8"):
        findings.append({
            "source": "Android Manifest Audit",
            "severity": "MEDIUM",
            "confidence": "HIGH",
            "title": "android:usesCleartextTraffic=\"true\" enabled globally",
            "location": "app/src/main/AndroidManifest.xml",
            "recommendation": "Restrict cleartext HTTP only to debug/LAN networkSecurityConfig before public Play Store release; enforce HTTPS in release.",
        })

    # Inspect PHP CORS & security headers safely if local Apache is running
    api_url = os.getenv("MOTOBUDDY_API_URL", "http://localhost/motobuddy_api").rstrip("/")
    try:
        r = requests.get(f"{api_url}/api/v1/health.php", timeout=3)
        acao = r.headers.get("Access-Control-Allow-Origin", "")
        if acao == "*":
            findings.append({
                "source": "HTTP Header Inspection",
                "severity": "MEDIUM",
                "confidence": "HIGH",
                "title": "Wildcard CORS Access-Control-Allow-Origin: *",
                "location": f"{api_url}/api/v1/health.php",
                "recommendation": "Restrict CORS Access-Control-Allow-Origin to explicit trusted production web origins instead of '*'.",
            })
        for hdr in ["X-Content-Type-Options", "X-Frame-Options", "Content-Security-Policy"]:
            if hdr not in r.headers:
                findings.append({
                    "source": "HTTP Header Inspection",
                    "severity": "LOW",
                    "confidence": "HIGH",
                    "title": f"Missing defensive HTTP header: {hdr}",
                    "location": f"{api_url}/api/v1/health.php",
                    "recommendation": f"Configure Apache/.htaccess to emit {hdr} on API and frontend responses.",
                })
    except Exception:
        pass

    return findings


def run():
    started = dt.datetime.now(dt.timezone.utc)
    junit_path = REPORTS_DIR / "security_junit.xml"
    html_path = REPORTS_DIR / "security_report.html"
    json_path = REPORTS_DIR / "security_summary.json"
    findings_path = REPORTS_DIR / "security_findings.json"
    csv_path = REPORTS_DIR / "security_results.csv"

    cmd = [
        sys.executable,
        "-m",
        "pytest",
        str(SECURITY_DIR / "scanners" / "test_api_security.py"),
        f"--junitxml={junit_path}",
        f"--html={html_path}",
        "--self-contained-html",
        "-v",
    ]
    proc = subprocess.run(cmd, cwd=str(SECURITY_DIR), capture_output=True, text=True)
    ended = dt.datetime.now(dt.timezone.utc)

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

    findings = collect_static_and_header_findings()
    findings_path.write_text(json.dumps(findings, indent=2), encoding="utf-8")

    passed = sum(1 for c in cases if c["status"] == "Passed")
    failed = sum(1 for c in cases if c["status"] == "Failed")
    blocked = sum(1 for c in cases if c["status"] == "Blocked")
    executed = passed + failed

    summary = {
        "suite": "Security and Vulnerability Testing",
        "timestampUtc": ended.isoformat(),
        "durationSeconds": round((ended - started).total_seconds(), 2),
        "totalAutomatedChecks": len(cases),
        "executed": executed,
        "passed": passed,
        "failed": failed,
        "blockedOrSkipped": blocked,
        "passPercentageOfExecuted": round((passed / executed) * 100, 2) if executed > 0 else 0.0,
        "findingsCount": len(findings),
        "manualCatalogCases": 300,
        "exitCode": proc.returncode,
        "cases": cases,
        "findings": findings,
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
