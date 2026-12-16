"""Appium and Android driver configuration for MotoBuddy Mobile UI Automation."""

import os
from pathlib import Path
from typing import Any, Dict

PROJECT_ROOT = Path(__file__).resolve().parents[3]
DEFAULT_APK_PATH = PROJECT_ROOT / "app" / "build" / "outputs" / "apk" / "debug" / "app-arm64-v8a-debug.apk"


def get_appium_server_url() -> str:
    return os.getenv("APPIUM_SERVER_URL", "http://127.0.0.1:4723")


def get_android_capabilities() -> Dict[str, Any]:
    apk_env = os.getenv("ANDROID_APK_PATH", "").strip()
    apk_path = Path(apk_env) if apk_env else DEFAULT_APK_PATH
    if not apk_path.is_absolute():
        apk_path = (PROJECT_ROOT / "testing" / apk_env).resolve()

    caps: Dict[str, Any] = {
        "platformName": "Android",
        "appium:automationName": "UiAutomator2",
        "appium:appPackage": "com.example.motobuddy",
        "appium:appActivity": "com.example.motobuddy.MainActivity",
        "appium:newCommandTimeout": 120,
        "appium:autoGrantPermissions": True,
        "appium:noReset": False,
        "appium:disableWindowAnimation": True,
    }
    udid = os.getenv("ANDROID_UDID", "").strip()
    if udid:
        caps["appium:udid"] = udid
    if apk_path.exists():
        caps["appium:app"] = str(apk_path)
    return caps
