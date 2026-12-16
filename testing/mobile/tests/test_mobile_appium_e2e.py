"""Executable Appium UI Automation Suite for MotoBuddy Android App.

Requires an active Appium 2 server (APPIUM_SERVER_URL) and connected Android device/emulator.
Cleanly skips when no device/Appium server is attached so CI/host checks stay honest.
"""

import os
import pytest
import requests

from config.appium_config import get_android_capabilities, get_appium_server_url
from pages.garage_page import GarageMobilePage
from pages.login_page import LoginMobilePage
from pages.main_host_page import MainHostMobilePage
from pages.mechanic_page import MechanicMobilePage


@pytest.fixture(scope="module")
def driver():
    server_url = get_appium_server_url()
    try:
        resp = requests.get(f"{server_url.rstrip('/')}/status", timeout=2)
        if resp.status_code != 200:
            pytest.skip(f"Appium server at {server_url} returned HTTP {resp.status_code}")
    except Exception:
        pytest.skip(f"Appium server not running at {server_url}; attach device & start Appium to run UI suite.")

    from appium import webdriver
    from appium.options.android import UiAutomator2Options

    options = UiAutomator2Options().load_capabilities(get_android_capabilities())
    drv = webdriver.Remote(server_url, options=options)
    yield drv
    drv.quit()


def test_mob_launch_and_guest_mode_navigation(driver):
    login = LoginMobilePage(driver)
    if login.is_text_visible("Continue as Guest"):
        login.tap_continue_as_guest()

    host = MainHostMobilePage(driver)
    assert host.is_text_visible("Home")
    host.go_to_explore()
    host.go_to_mechanic()
    host.go_to_profile()
    host.go_to_home()


def test_mob_guest_mechanic_offline_diagnosis(driver):
    host = MainHostMobilePage(driver)
    host.go_to_mechanic()
    mech = MechanicMobilePage(driver)
    mech.ask_symptom("Chain makes clicking noise at 40 kmph")
    assert mech.is_text_visible("Offline") or mech.is_text_visible("Chain")


def test_mob_guest_garage_navigation(driver):
    host = MainHostMobilePage(driver)
    host.go_to_profile()
    assert host.is_text_visible("Garage") or host.is_text_visible("Bike")
    garage = GarageMobilePage(driver)
    assert garage.is_text_visible("Service") or garage.is_text_visible("Edit")
