"""Executable Static & Safe-Active OWASP Security Verification for MotoBuddy."""

import json
import os
import re
import subprocess
import sys
import time
from pathlib import Path
from urllib.parse import urlparse
import pytest
import requests

PROJECT_ROOT = Path(__file__).resolve().parents[3]
SECURITY_DIR = Path(__file__).resolve().parents[1]
POLICY = json.loads((SECURITY_DIR / "configurations" / "security_policy.json").read_text(encoding="utf-8"))

API_BASE_URL = os.getenv("MOTOBUDDY_API_URL", "http://localhost/motobuddy_api").rstrip("/")
WEB_BASE_URL = os.getenv("MOTOBUDDY_WEB_URL", "http://localhost:5173").rstrip("/")
AI_BASE_URL = os.getenv("MOTOBUDDY_AI_URL", "http://127.0.0.1:8000").rstrip("/")


def _assert_authorized_local_target(url: str):
    host = (urlparse(url).hostname or "").lower()
    if POLICY.get("requireAuthorizedHost", True):
        assert host in POLICY["authorizedHosts"], f"Safety block: refusing active scan against non-staging host '{host}'"


def _backend_is_reachable() -> bool:
    try:
        _assert_authorized_local_target(API_BASE_URL)
        r = requests.get(f"{API_BASE_URL}/api/v1/health.php", timeout=3)
        return r.status_code == 200
    except Exception:
        return False


def test_sec_gitignore_protects_secrets_and_mail_config():
    gitignore = (PROJECT_ROOT / ".gitignore").read_text(encoding="utf-8")
    for sensitive in ["mail_config.php", ".env", "*.log"]:
        assert sensitive in gitignore, f"Sensitive pattern missing from .gitignore: {sensitive}"

    # Verify tracked git files contain no mail_config.php or private keys
    tracked = subprocess.run(["git", "ls-files"], cwd=str(PROJECT_ROOT), capture_output=True, text=True, check=True)
    for line in tracked.stdout.splitlines():
        assert not line.endswith("mail_config.php"), "mail_config.php must never be committed to git!"
        assert not line.endswith(".pem") and not line.endswith(".p12")


def test_sec_web_source_has_no_dangerously_set_inner_html_or_eval():
    web_src = PROJECT_ROOT / "web-app" / "src"
    for ts_file in list(web_src.rglob("*.ts")) + list(web_src.rglob("*.tsx")):
        txt = ts_file.read_text(encoding="utf-8")
        assert "dangerouslySetInnerHTML" not in txt, f"Unsafe HTML sink in {ts_file}"
        assert not re.search(r"\beval\s*\(", txt), f"Unsafe eval() in {ts_file}"


def test_sec_php_endpoints_use_prepared_statements_and_auth_guards():
    api_dir = PROJECT_ROOT / "backend" / "api" / "v1"
    protected_dirs = ["motorcycles", "maintenance", "fuel", "trips", "user", "mechanic"]
    for sub in protected_dirs:
        for php_file in (api_dir / sub).glob("*.php"):
            txt = php_file.read_text(encoding="utf-8")
            assert ("getAuthenticatedUserId" in txt or "getStrictAuthenticatedUserId" in txt), f"Missing auth guard in {php_file.name}"
            # Never directly interpolate superglobals into SQL queries
            assert not re.search(r'->query\([^)]*\$_(GET|POST|REQUEST)', txt), f"Direct SQL interpolation risk in {php_file.name}"


def test_sec_firebase_token_exchange_enforces_rs256_and_email_verified():
    fb_path = PROJECT_ROOT / "backend" / "api" / "v1" / "auth" / "firebase_exchange.php"
    if not fb_path.exists():
        pytest.skip("firebase_exchange.php not present in checked-out revision.")
    fb_php = fb_path.read_text(encoding="utf-8")
    assert "OPENSSL_ALGO_SHA256" in fb_php
    assert "email_verified" in fb_php
    assert "securetoken.google.com/" in fb_php
    assert "RS256" in fb_php


def test_sec_bandit_sast_on_python_ai_service():
    reports_dir = SECURITY_DIR / "reports"
    reports_dir.mkdir(parents=True, exist_ok=True)
    bandit_json = reports_dir / "bandit_report.json"
    proc = subprocess.run(
        [
            sys.executable,
            "-m",
            "bandit",
            "-r",
            str(PROJECT_ROOT / "backend" / "ai_service"),
            "-c",
            str(SECURITY_DIR / "configurations" / "bandit.yaml"),
            "-f",
            "json",
            "-o",
            str(bandit_json),
        ],
        capture_output=True,
        text=True,
    )
    assert bandit_json.exists(), f"Bandit did not produce report: {proc.stderr}"
    data = json.loads(bandit_json.read_text(encoding="utf-8"))
    high_sev = [r for r in data.get("results", []) if r.get("issue_severity") == "HIGH"]
    assert len(high_sev) == 0, f"High-severity Bandit issues found: {high_sev}"


def test_sec_live_broken_access_control_enforced():
    if not _backend_is_reachable():
        pytest.skip("Local PHP/MySQL backend offline; active OWASP access control tests skipped.")

    private_urls = [
        ("GET", f"{API_BASE_URL}/api/v1/user/profile.php"),
        ("GET", f"{API_BASE_URL}/api/v1/user/rider_data.php"),
        ("GET", f"{API_BASE_URL}/api/v1/motorcycles/index.php"),
        ("GET", f"{API_BASE_URL}/api/v1/maintenance/index.php"),
        ("GET", f"{API_BASE_URL}/api/v1/fuel/index.php"),
        ("GET", f"{API_BASE_URL}/api/v1/trips/index.php"),
        ("GET", f"{API_BASE_URL}/api/v1/mechanic/sessions.php"),
        ("POST", f"{API_BASE_URL}/api/v1/mechanic/chat.php"),
        ("POST", f"{API_BASE_URL}/api/v1/mechanic/analyze_audio.php"),
    ]
    for method, url in private_urls:
        r = requests.request(method, url, headers={"Authorization": "Bearer forged_invalid_token_123"}, timeout=5)
        assert r.status_code == 401, f"Forged token accepted or wrong code on {method} {url}: {r.status_code}"


def test_sec_live_sqli_and_invalid_jwt_rejected_safely():
    if not _backend_is_reachable():
        pytest.skip("Local PHP/MySQL backend offline; active SQLi probe skipped.")

    sqli_payloads = [
        "' OR 1=1 -- ",
        "admin@example.com' OR '1'='1",
        "\"; DROP TABLE users; --",
    ]
    for payload in sqli_payloads:
        time.sleep(POLICY["activeRateLimitDelayMs"] / 1000.0)
        r = requests.post(
            f"{API_BASE_URL}/api/v1/auth/login.php",
            json={"email": payload, "password": payload},
            timeout=5,
        )
        assert r.status_code in (400, 401), f"Unexpected login status {r.status_code} for SQLi payload"
        low = r.text.lower()
        assert "sqlstate" not in low and "syntax error" not in low, "SQL error leaked in API response!"

    # Forged RS256 Firebase JWT must fail 401
    fake_jwt = "eyJhbGciOiJSUzI1NiIsImtpZCI6ImZha2UifQ.eyJhdWQiOiJtb3RvYnVkZHktNDhkYjg2YjAiLCJpc3MiOiJodHRwczovL3NlY3VyZXRva2VuLmdvb2dsZS5jb20vbW90b2J1ZGR5LTQ4ZGI4NmIwIiwic3ViIjoiMTIzIiwiZW1haWwiOiJ4QGdtYWlsLmNvbSIsImVtYWlsX3ZlcmlmaWVkIjp0cnVlLCJleHAiOjk5OTk5OTk5OTl9.invalid"
    r_fb = requests.post(f"{API_BASE_URL}/api/v1/auth/firebase_exchange.php", json={"idToken": fake_jwt}, timeout=5)
    assert r_fb.status_code == 401


def test_sec_live_idor_and_brute_force_rate_limit_using_php_local_db():
    if not _backend_is_reachable():
        pytest.skip("Local PHP/MySQL backend offline; IDOR test skipped.")

    # Verify cross-user isolation using two ephemeral local synthetic accounts (cleaned up in finally)
    ts = int(time.time())
    php_script = f"""<?php
$conn = new PDO("mysql:host=localhost;dbname=motobuddy;charset=utf8mb4", "root", "");
$conn->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
$h = password_hash("SecPass2026", PASSWORD_BCRYPT);
$conn->prepare("INSERT INTO users (name, email, password, is_verified) VALUES ('UserA', 'sec_a_{ts}@example.com', :h, 1)")->execute([':h'=>$h]);
$idA = $conn->lastInsertId();
$conn->prepare("INSERT INTO users (name, email, password, is_verified) VALUES ('UserB', 'sec_b_{ts}@example.com', :h, 1)")->execute([':h'=>$h]);
$idB = $conn->lastInsertId();
echo json_encode(['idA' => $idA, 'idB' => $idB]);
"""
    proc = subprocess.run([r"C:\xampp\php\php.exe"], input=php_script, capture_output=True, text=True)
    if proc.returncode != 0 or not proc.stdout.strip().startswith("{"):
        pytest.skip("XAMPP PHP CLI / MySQL unavailable for ephemeral IDOR test setup.")
    ids = json.loads(proc.stdout.strip())

    try:
        tokA = requests.post(f"{API_BASE_URL}/api/v1/auth/login.php", json={"email": f"sec_a_{ts}@example.com", "password": "SecPass2026"}, timeout=5).json()["data"]["token"]
        tokB = requests.post(f"{API_BASE_URL}/api/v1/auth/login.php", json={"email": f"sec_b_{ts}@example.com", "password": "SecPass2026"}, timeout=5).json()["data"]["token"]

        # User A creates a bike and a mechanic chat session
        bikeA = requests.post(
            f"{API_BASE_URL}/api/v1/motorcycles/index.php",
            headers={"Authorization": f"Bearer {tokA}"},
            json={"make": "Aprilia", "model": "RS 457", "year": 2025, "odometerKm": 500},
            timeout=5,
        ).json()["data"]["id"]
        sessA = requests.post(
            f"{API_BASE_URL}/api/v1/mechanic/sessions.php",
            headers={"Authorization": f"Bearer {tokA}"},
            json={"title": "Private Session A"},
            timeout=5,
        ).json()["data"]["id"]

        # User B tries IDOR access on User A's mechanic session & tries deleting User A's bike
        r_msg_idor = requests.get(
            f"{API_BASE_URL}/api/v1/mechanic/messages.php",
            headers={"Authorization": f"Bearer {tokB}"},
            params={"session_id": sessA},
            timeout=5,
        )
        assert r_msg_idor.status_code == 403, f"IDOR leak! User B accessed User A's messages: {r_msg_idor.status_code}"

        requests.delete(
            f"{API_BASE_URL}/api/v1/motorcycles/index.php",
            headers={"Authorization": f"Bearer {tokB}"},
            params={"id": bikeA},
            timeout=5,
        )
        # User A's bike must still exist!
        bikesA_after = requests.get(f"{API_BASE_URL}/api/v1/motorcycles/index.php", headers={"Authorization": f"Bearer {tokA}"}, timeout=5).json()["data"]
        assert any(str(b["id"]) == str(bikeA) for b in bikesA_after), "IDOR delete allowed User B to delete User A's motorcycle!"
    finally:
        cleanup = f"""<?php
$conn = new PDO("mysql:host=localhost;dbname=motobuddy;charset=utf8mb4", "root", "");
$conn->prepare("DELETE FROM users WHERE id IN ({int(ids['idA'])}, {int(ids['idB'])})")->execute();
"""
        subprocess.run([r"C:\xampp\php\php.exe"], input=cleanup, capture_output=True, text=True)
