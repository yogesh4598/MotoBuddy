"""Page Object for MotoBuddy Android Login, Register, and Guest Preview flows."""

from pages.base_page import BaseMobilePage


class LoginMobilePage(BaseMobilePage):
    def enter_email(self, email: str) -> None:
        self.enter_text_near_label("Email", email)

    def enter_password(self, password: str) -> None:
        self.enter_text_near_label("Password", password)

    def tap_sign_in(self) -> None:
        self.tap_text("Sign In")

    def tap_continue_as_guest(self) -> None:
        self.tap_text("Continue as Guest")

    def tap_register_link(self) -> None:
        self.tap_text("Register")

    def tap_forgot_password(self) -> None:
        self.tap_text("Forgot Password")
