"""Executable Mobile Architecture, Manifest, API Contract, and APK Verification Tests."""

import json
import os
import re
import xml.etree.ElementTree as ET
from pathlib import Path
import pytest
import requests

from config.mobile_settings import (
    API_BASE_URL,
    ANDROID_DEBUG_APK_DIR,
    ANDROID_GRADLE_FILE,
    ANDROID_MANIFEST_PATH,
    ANDROID_UNIT_TEST_RESULTS,
    FIXTURES_PATH,
    PROJECT_ROOT,
)

FIXTURES = json.loads(FIXTURES_PATH.read_text(encoding="utf-8"))
APP_JAVA_DIR = PROJECT_ROOT / "app" / "src" / "main" / "java" / "com" / "example" / "motobuddy"


def test_android_manifest_declares_core_permissions_and_launcher():
    assert ANDROID_MANIFEST_PATH.exists(), "AndroidManifest.xml missing"
    content = ANDROID_MANIFEST_PATH.read_text(encoding="utf-8")
    assert "android.permission.INTERNET" in content
    assert "android.permission.ACCESS_FINE_LOCATION" in content
    assert "android.permission.RECORD_AUDIO" in content
    assert ".MainActivity" in content
    assert 'android.intent.action.MAIN' in content
    assert 'android.intent.category.LAUNCHER' in content


def test_gradle_defines_package_min_sdk_and_required_libraries():
    gradle_text = ANDROID_GRADLE_FILE.read_text(encoding="utf-8")
    assert 'namespace = "com.example.motobuddy"' in gradle_text
    assert 'applicationId = "com.example.motobuddy"' in gradle_text
    assert "minSdk = 24" in gradle_text
    for lib in ["org.maplibre.gl:android-sdk", "play-services-location", "text-recognition", "onnxruntime-android", "retrofit2:retrofit"]:
        assert lib in gradle_text, f"Missing expected dependency: {lib}"


def test_navigation_graph_contains_expected_four_tabs_and_screens():
    nav_file = APP_JAVA_DIR / "navigation" / "AppNavigation.kt"
    assert nav_file.exists()
    nav_text = nav_file.read_text(encoding="utf-8")
    for route_ref in [
        "Screen.Login.route",
        "Screen.Register.route",
        "Screen.MainHost.route",
        "Screen.Dashboard.route",
        "Screen.MyBike.route",
        "Screen.MyProfile.route",
        "Screen.MechanicAssistant.route",
        "Screen.LiveNavigation.route",
        "Screen.EmergencySOS.route",
    ]:
        assert route_ref in nav_text, f"Route missing from AppNavigation: {route_ref}"

    host_file = APP_JAVA_DIR / "ui" / "screens" / "home" / "MainHostScreen.kt"
    host_text = host_file.read_text(encoding="utf-8")
    for tab in ["Home", "Explore", "Mechanic", "Profile"]:
        assert tab in host_text, f"Bottom nav tab missing: {tab}"


def test_retrofit_endpoints_match_existing_php_backend_files():
    api_iface = APP_JAVA_DIR / "data" / "remote" / "api" / "MotoBuddyApiService.kt"
    assert api_iface.exists()
    text = api_iface.read_text(encoding="utf-8")
    declared = re.findall(r'@(?:GET|POST|PUT|DELETE)\("([^"]+)"\)', text)
    assert len(declared) >= 15
    for rel_endpoint in declared:
        php_path = PROJECT_ROOT / "backend" / rel_endpoint
        assert php_path.exists(), f"Android Retrofit endpoint missing in backend/: {rel_endpoint}"


def test_guest_mode_and_auth_manager_support_offline_access():
    auth_mgr = (APP_JAVA_DIR / "data" / "local" / "AuthManager.kt").read_text(encoding="utf-8")
    assert "saveAuthToken" in auth_mgr
    assert "clearSession" in auth_mgr
    assert "isLoggedIn" in auth_mgr
    if "enableGuestMode" in auth_mgr:
        assert "isGuestOnly" in auth_mgr
        assert "hasAppAccess" in auth_mgr


def test_android_unit_test_suite_exists_and_latest_xml_has_no_failures():
    unit_dir = PROJECT_ROOT / "app" / "src" / "test" / "java" / "com" / "example" / "motobuddy"
    kt_tests = list(unit_dir.glob("*Test.kt"))
    assert len(kt_tests) >= 5
    if ANDROID_UNIT_TEST_RESULTS.exists():
        xml_files = list(ANDROID_UNIT_TEST_RESULTS.glob("TEST-*.xml"))
        if xml_files:
            failures = 0
            total = 0
            for xf in xml_files:
                root = ET.fromstring(xf.read_text(encoding="utf-8"))
                total += int(root.attrib.get("tests", 0))
                failures += int(root.attrib.get("failures", 0)) + int(root.attrib.get("errors", 0))
            assert total > 0
            assert failures == 0, f"Gradle unit tests reported {failures} failure(s)"


def test_debug_apk_artifact_presence_when_built():
    apks = list(ANDROID_DEBUG_APK_DIR.glob("*.apk")) if ANDROID_DEBUG_APK_DIR.exists() else []
    if not apks:
        pytest.skip("Debug APK not built in current runner yet; run ./gradlew assembleDebug first.")
    assert any(a.stat().st_size > 1_000_000 for a in apks), "APK artifact unexpectedly small"


def test_mobile_platform_session_and_sync_contract_against_local_backend():
    try:
        health = requests.get(f"{API_BASE_URL}/api/v1/health.php", timeout=3)
    except Exception:
        pytest.skip("Local Apache/PHP backend not running; skipping live mobile backend contract check.")

    if health.status_code != 200:
        pytest.skip(f"Backend health returned HTTP {health.status_code}")

    # Verify protected endpoints enforce 401 when unauthenticated
    for ep in ["api/v1/motorcycles/index.php", "api/v1/maintenance/index.php", "api/v1/fuel/index.php", "api/v1/trips/index.php"]:
        res = requests.get(f"{API_BASE_URL}/{ep}", timeout=5)
        assert res.status_code == 401, f"Expected 401 on {ep}, got {res.status_code}"

    # Verify invalid emails are blocked on register
    for bad in FIXTURES["invalidEmails"]:
        res = requests.post(
            f"{API_BASE_URL}/api/v1/auth/register.php",
            json={"name": "Bad User", "email": bad, "password": "Password123"},
            timeout=5,
        )
        assert res.status_code in (400, 403), f"Invalid email {bad} unexpectedly accepted ({res.status_code})"
