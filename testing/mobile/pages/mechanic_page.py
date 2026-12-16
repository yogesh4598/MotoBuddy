"""Page Object for MotoBuddy Android AI Mechanic Workshop chat screen."""

from pages.base_page import BaseMobilePage


class MechanicMobilePage(BaseMobilePage):
    def ask_symptom(self, prompt: str) -> None:
        self.enter_text_near_label("symptoms", prompt)
        self.tap_by_send()

    def tap_by_send(self) -> None:
        self.find_by_content_desc("Send").click()

    def open_new_session(self) -> None:
        self.find_by_content_desc("New Chat").click()
