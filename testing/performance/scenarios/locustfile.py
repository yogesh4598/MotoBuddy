"""Locust Load & Performance Scenario for MotoBuddy Web, PHP API, MySQL, and Python AI Engine.

Note on Users:
- Locust simulates concurrent virtual users (simulated VUs), which are distinct from actual
  registered users in MySQL. Only optional ephemeral test accounts on local/staging are used.
Usage:
  locust -f testing/performance/scenarios/locustfile.py --host http://localhost --headless -u 10 -r 2 -t 30s
"""

import os
from urllib.parse import urlparse
from locust import HttpUser, between, task

AUTHORIZED_HOSTS = {"localhost", "127.0.0.1", "10.0.2.2"}
AI_BASE = os.getenv("MOTOBUDDY_AI_URL", "http://127.0.0.1:8000").rstrip("/")
WEB_BASE = os.getenv("MOTOBUDDY_WEB_URL", "http://localhost:5173").rstrip("/")


def _check_safe_host(url_or_host: str):
    parsed = urlparse(url_or_host if "://" in url_or_host else f"http://{url_or_host}")
    host = (parsed.hostname or "").lower()
    if host not in AUTHORIZED_HOSTS:
        raise RuntimeError(f"Safety stop: Locust host '{host}' is not in authorized local/staging list {AUTHORIZED_HOSTS}")


class RiderBrowseUser(HttpUser):
    """Simulates gradual web shell + PHP health + AI catalog browsing VUs."""

    wait_time = between(0.4, 1.2)

    def on_start(self):
        _check_safe_host(self.host)

    @task(3)
    def php_backend_health(self):
        self.client.get("/motobuddy_api/api/v1/health.php", name="PHP MySQL Health")

    @task(2)
    def ai_specs_catalog(self):
        self.client.get(f"{AI_BASE}/specs", name="Python AI Specs Catalog")

    @task(2)
    def ai_engine_predict(self):
        self.client.post(
            f"{AI_BASE}/predict",
            json={"message": "chain slack clicking at 40 kmph", "motorcycleModel": "Royal Enfield Himalayan 450", "odometerKm": 3200},
            name="Python AI Predict",
        )

    @task(1)
    def web_spa_shell(self):
        self.client.get(f"{WEB_BASE}/", name="Vite Web Shell")
