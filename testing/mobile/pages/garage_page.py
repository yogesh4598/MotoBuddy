"""Page Object for MotoBuddy Android My Bike / Garage and Service Logs screens."""

from pages.base_page import BaseMobilePage


class GarageMobilePage(BaseMobilePage):
    def open_edit_bike(self) -> None:
        self.tap_text("Edit Bike")

    def open_service_logs(self) -> None:
        self.tap_text("Service")

    def open_wear_scanner(self) -> None:
        self.tap_text("Visual Part Check")
