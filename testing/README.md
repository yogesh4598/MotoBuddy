# MotoBuddy Complete QA, Automation, Security & Performance Framework

Isolated multi-layer testing framework covering the **MotoBuddy Android App (Kotlin/Compose)**, **Website (React/Vite/TypeScript)**, **PHP/MySQL Backend**, and **Python FastAPI AI Service** — complete with **1,200 structured test cases** in Excel and automated **GitHub Actions** CI/CD workflows.

---

## 1. Framework Architecture

```text
testing/
├── README.md
├── requirements.txt
├── run_all.py                          # Cross-suite runner & consolidated HTML/JSON/CSV generator
├── .env.example                        # Local/staging target template (never commit secrets)
├── mobile/
│   ├── config/                         # Appium UiAutomator2 capabilities & Android paths
│   ├── pages/                          # Mobile Page Objects (Login, MainHost, Garage, Mechanic)
│   ├── tests/                          # Contract/APK/API pytest + Appium E2E suite
│   ├── run_mobile_tests.py
│   └── reports/                        # HTML, JSON, CSV, JUnit XML
├── website/
│   ├── package.json                    # Isolated @playwright/test setup
│   ├── playwright.config.ts
│   ├── pages/                          # Web Page Objects (Login, Dashboard, Garage, Mechanic, Touring)
│   ├── tests/                          # Playwright E2E specs (auth, 22 routes, CRUD, AI/XSS)
│   ├── run_website_tests.mjs
│   └── reports/                        # Playwright HTML, artifacts, JSON, CSV, JUnit XML
├── security/
│   ├── configurations/                 # bandit.yaml, zap-baseline.conf, security_policy.json
│   ├── scanners/                       # Bandit SAST + OWASP API & IDOR/SQLi/Header verification
│   └── reports/                        # security_findings.json, bandit_report.json, HTML/CSV/XML
├── performance/
│   ├── configurations/                 # Gradual stepped VU profiles (1 -> 5 -> 10 -> 25 VUs)
│   ├── scenarios/                      # locustfile.py & k6_api_smoke.js
│   ├── scripts/run_performance_suite.py
│   └── reports/                        # Latency percentiles (p50/p95/p99), RPS, HTML/CSV/XML
├── test-cases/
│   ├── test_catalog_data.py
│   ├── generate_excel_suite.py
│   └── Complete_Software_Testing_Suite.xlsx  # 1,200 cases across 4 sheets + Summary Dashboard
├── test-data/
│   └── fixtures.json
└── documentation/
    ├── ARCHITECTURE_AND_COVERAGE.md
    └── DEFECT_AND_SECURITY_NOTES.md
```

---

## 2. Prerequisites & Setup

### Required Software
- **Python 3.11+** (venv with `testing/requirements.txt`: `openpyxl`, `pytest`, `pytest-html`, `requests`, `bandit`, `locust`, `Appium-Python-Client`)
- **Node.js 20+** and `npm`
- **Java 17/21 & Android SDK** (for `./gradlew testDebugUnitTest assembleDebug` and optional Appium/emulator)
- **XAMPP (Apache + MariaDB/MySQL)** + **Python Uvicorn (`127.0.0.1:8000`)** for live integration, security, and load runs

### One-Time Setup
```powershell
# 1. Python isolated virtual environment
python -m venv testing\.venv
testing\.venv\Scripts\pip.exe install -r testing\requirements.txt

# 2. Playwright dependencies
Set-Location testing\website
npm.cmd install
# Optional if Chrome/Edge channel isn't present locally:
# npx.cmd playwright install chromium
```

Copy `testing\.env.example` to `testing\.env` if customizing local host URLs.

---

## 3. Running Individual & Full Test Suites

### Mobile Automation & Contract Suite
```powershell
# Build & run Kotlin unit tests first
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon

# Run Mobile pytest (Manifest, Gradle, Retrofit->PHP contract, APK & live backend check + Appium if attached)
testing\.venv\Scripts\python.exe testing\mobile\run_mobile_tests.py
```

### Website Automation (Playwright + Vitest)
```powershell
# React/Vite unit tests
Set-Location web-app; npm.cmd test; npm.cmd run build

# Playwright browser E2E suite (starts Vite automatically if not running)
Set-Location ..\testing\website
node run_website_tests.mjs
```

### Security & Vulnerability Testing
```powershell
# Bandit SAST + Static Source Checks + Authorized Local OWASP API/IDOR/SQLi/Header checks
testing\.venv\Scripts\python.exe testing\security\scanners\run_security_suite.py

# Optional OWASP ZAP baseline (Docker):
# docker run --rm --network host -v "${PWD}:/zap/wrk" ghcr.io/zaproxy/zaproxy:stable zap-baseline.py -t http://localhost:5173 -c testing/security/configurations/zap-baseline.conf -r testing/security/reports/zap_web_report.html
```

### Load & Performance Testing
```powershell
# Controlled stepped VU benchmark (1 -> 5 -> 10 VUs against local staging only)
testing\.venv\Scripts\python.exe testing\performance\scripts\run_performance_suite.py

# Optional Locust headless run:
# testing\.venv\Scripts\locust.exe -f testing\performance\scenarios\locustfile.py --host http://localhost --headless -u 10 -r 2 -t 20s

# Optional k6 stepped smoke run:
# k6 run testing\performance\scenarios\k6_api_smoke.js
```

### Run Everything Together & Build Consolidated Report
```powershell
testing\.venv\Scripts\python.exe testing\run_all.py
```

---

## 4. Excel Test Case Workbook (1,200 Cases)

Open `testing/test-cases/Complete_Software_Testing_Suite.xlsx` in Microsoft Excel or LibreOffice Calc.
- Worksheets: **Mobile Application Testing (300)**, **Website Testing (300)**, **Security Testing (300)**, **Load and Performance Testing (300)**, and **Summary Dashboard**.
- All cases initialize strictly to **`Not Executed`**; updating `Execution Status` dropdowns dynamically recalculates `Executed`, `Passed`, `Failed`, `Blocked`, `Pass %`, and progress bars on `Summary Dashboard`.
- Regenerate anytime via: `testing\.venv\Scripts\python.exe testing\test-cases\generate_excel_suite.py`.

---

## 5. GitHub Actions Workflows

Located in `.github/workflows/`:
1. `mobile-tests.yml` — Runs Android Gradle unit tests, debug APK assembly, and Python mobile contract tests on push/PR + manual dispatch.
2. `website-tests.yml` — Runs `web-app` Vitest + production Vite build + Playwright Chromium E2E tests on push/PR + manual dispatch.
3. `security-tests.yml` — Runs Bandit SAST + static OWASP verification on push/PR, and full dependency audit / manual OWASP checks via `workflow_dispatch`.
4. `performance-tests.yml` — Manual (`workflow_dispatch`) benchmark runner that starts FastAPI + Vite locally on the CI runner, executes controlled stepped benchmarks, and uploads HTML/JSON/CSV/XML artifacts.

*(Reports are uploaded as workflow artifacts without committing secrets or customer data.)*

---

## 6. Interpreting Reports & Limitations

- Every suite writes `.json`, `.csv`, `_junit.xml`, and `.html` reports under `testing/<category>/reports/`.
- Consolidated metrics appear in `testing/CONSOLIDATED_REPORT.html` and `testing/CONSOLIDATED_SUMMARY.json`.
- Hardware-dependent Appium E2E tests require an attached device/emulator (`adb devices`) and Appium 2; on headless machines or standard CI runners without nested KVM emulators, `test_mobile_contract_and_apk.py` and Gradle unit tests execute while `test_mobile_appium_e2e.py` skips cleanly and reports `Blocked/Skipped`.
