"""Reusable BasePage for Appium UiAutomator2 interactions with Compose UI."""

from typing import Optional


class BaseMobilePage:
    def __init__(self, driver):
        self.driver = driver

    def find_by_text(self, text: str, exact: bool = False):
        from appium.webdriver.common.appiumby import AppiumBy

        if exact:
            expr = f'new UiSelector().text("{text}")'
        else:
            expr = f'new UiSelector().textContains("{text}")'
        return self.driver.find_element(AppiumBy.ANDROID_UIAUTOMATOR, expr)

    def find_by_content_desc(self, desc: str):
        from appium.webdriver.common.appiumby import AppiumBy

        return self.driver.find_element(AppiumBy.ACCESSIBILITY_ID, desc)

    def tap_text(self, text: str, exact: bool = False) -> None:
        self.find_by_text(text, exact=exact).click()

    def is_text_visible(self, text: str, exact: bool = False) -> bool:
        try:
            el = self.find_by_text(text, exact=exact)
            return bool(el and el.is_displayed())
        except Exception:
            return False

    def enter_text_near_label(self, label: str, value: str) -> None:
        from appium.webdriver.common.appiumby import AppiumBy

        xpath = f'//android.widget.EditText[.//*[contains(@text,"{label}")] or contains(@hint,"{label}") or contains(@text,"{label}")]'
        field = self.driver.find_element(AppiumBy.XPATH, xpath)
        field.click()
        field.clear()
        field.send_keys(value)

    def press_back(self) -> None:
        self.driver.back()

    def current_activity(self) -> Optional[str]:
        try:
            return self.driver.current_activity
        except Exception:
            return None
