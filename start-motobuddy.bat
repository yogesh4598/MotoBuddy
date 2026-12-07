@echo off
setlocal
set "ROOT=%~dp0"

powershell -NoProfile -ExecutionPolicy Bypass -File "%ROOT%scripts\ensure-ai-service.ps1"
if errorlevel 1 (
    echo [MotoBuddy] Failed to start Python AI service. Press any key to close.
    pause
    exit /b 1
)

if /I "%~1"=="web" (
    cd /d "%ROOT%web-app"
    npm.cmd run dev
)
