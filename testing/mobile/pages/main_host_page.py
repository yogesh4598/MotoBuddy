"""Page Object for MotoBuddy 4-tab Bottom Navigation Host (Home, Explore, Mechanic, Profile)."""

from pages.base_page import BaseMobilePage


class MainHostMobilePage(BaseMobilePage):
    def go_to_home(self) -> None:
        self.tap_text("Home", exact=True)

    def go_to_explore(self) -> None:
        self.tap_text("Explore", exact=True)

    def go_to_mechanic(self) -> None:
        self.tap_text("Mechanic", exact=True)

    def go_to_profile(self) -> None:
        self.tap_text("Profile", exact=True)
