"""Shared environment helpers for MotoBuddy mobile API, APK, and Gradle test checks."""

import os
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parents[3]
TESTING_ROOT = PROJECT_ROOT / "testing"
FIXTURES_PATH = TESTING_ROOT / "test-data" / "fixtures.json"
REPORTS_DIR = TESTING_ROOT / "mobile" / "reports"

API_BASE_URL = os.getenv("MOTOBUDDY_API_URL", "http://localhost/motobuddy_api").rstrip("/")
AI_BASE_URL = os.getenv("MOTOBUDDY_AI_URL", "http://127.0.0.1:8000").rstrip("/")
ANDROID_PROJECT_DIR = PROJECT_ROOT
ANDROID_MANIFEST_PATH = PROJECT_ROOT / "app" / "src" / "main" / "AndroidManifest.xml"
ANDROID_GRADLE_FILE = PROJECT_ROOT / "app" / "build.gradle.kts"
ANDROID_UNIT_TEST_RESULTS = PROJECT_ROOT / "app" / "build" / "test-results" / "testDebugUnitTest"
ANDROID_DEBUG_APK_DIR = PROJECT_ROOT / "app" / "build" / "outputs" / "apk" / "debug"
