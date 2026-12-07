param(
    [int]$Port = 8000,
    [int]$TimeoutSeconds = 20
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
$healthUrl = "http://127.0.0.1:$Port/health"

function Test-AiHealth {
    try {
        $resp = Invoke-RestMethod -Uri $healthUrl -TimeoutSec 2 -ErrorAction Stop
        return ($resp.status -eq "ok")
    } catch {
        return $false
    }
}

if (Test-AiHealth) {
    Write-Host "MotoBuddy AI service is already running at http://127.0.0.1:$Port"
    exit 0
}

$pythonCmd = Get-Command python -ErrorAction SilentlyContinue
$pythonExe = if ($pythonCmd) { $pythonCmd.Source } else { $null }

if (-not $pythonExe) {
    $candidates = @(
        "$env:LOCALAPPDATA\Python\pythoncore-3.15-64\python.exe",
        "$env:LOCALAPPDATA\Programs\Python\Python313\python.exe",
        "$env:LOCALAPPDATA\Programs\Python\Python312\python.exe",
        "$env:LOCALAPPDATA\Programs\Python\Python311\python.exe"
    )
    $pythonExe = $candidates | Where-Object { Test-Path $_ } | Select-Object -First 1
}

if (-not $pythonExe) {
    Write-Error "Python executable not found in PATH or standard Windows install paths."
    exit 1
}

$logDir = Join-Path $repoRoot "backend\ai_service"
$stdoutLog = Join-Path $logDir "ai_service.log"
$stderrLog = Join-Path $logDir "ai_service.err.log"

$argsList = @(
    "-m", "uvicorn",
    "backend.ai_service.app:app",
    "--host", "127.0.0.1",
    "--port", "$Port"
)

Start-Process `
    -FilePath $pythonExe `
    -ArgumentList $argsList `
    -WorkingDirectory $repoRoot `
    -WindowStyle Hidden `
    -RedirectStandardOutput $stdoutLog `
    -RedirectStandardError $stderrLog | Out-Null

$deadline = (Get-Date).AddSeconds($TimeoutSeconds)
while ((Get-Date) -lt $deadline) {
    Start-Sleep -Milliseconds 400
    if (Test-AiHealth) {
        Write-Host "Started MotoBuddy AI service in background at http://127.0.0.1:$Port"
        exit 0
    }
}

Write-Warning "AI service process launched, but health check did not respond within $TimeoutSeconds s. Check $stderrLog."
exit 1
