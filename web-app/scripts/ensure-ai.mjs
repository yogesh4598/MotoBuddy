import fs from 'node:fs';
import path from 'node:path';
import { spawn } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(__dirname, '..', '..');
const healthUrl = 'http://127.0.0.1:8000/health';

async function isHealthy() {
  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 1200);
    const res = await fetch(healthUrl, { signal: controller.signal });
    clearTimeout(timer);
    return res.ok;
  } catch {
    return false;
  }
}

function resolvePythonExecutable() {
  if (process.platform === 'win32' && process.env.LOCALAPPDATA) {
    const candidates = [
      path.join(process.env.LOCALAPPDATA, 'Python', 'pythoncore-3.15-64', 'python.exe'),
      path.join(process.env.LOCALAPPDATA, 'Programs', 'Python', 'Python313', 'python.exe'),
      path.join(process.env.LOCALAPPDATA, 'Programs', 'Python', 'Python312', 'python.exe'),
      path.join(process.env.LOCALAPPDATA, 'Programs', 'Python', 'Python311', 'python.exe'),
    ];
    for (const candidate of candidates) {
      if (fs.existsSync(candidate)) return candidate;
    }
  }
  return 'python';
}

async function main() {
  if (await isHealthy()) {
    console.log('[MotoBuddy AI] Already running at http://127.0.0.1:8000');
    return;
  }

  const aiDir = path.join(repoRoot, 'backend', 'ai_service');
  const outFd = fs.openSync(path.join(aiDir, 'ai_service.log'), 'a');
  const errFd = fs.openSync(path.join(aiDir, 'ai_service.err.log'), 'a');
  const pythonExe = resolvePythonExecutable();

  try {
    const child = spawn(
      pythonExe,
      ['-m', 'uvicorn', 'backend.ai_service.app:app', '--host', '127.0.0.1', '--port', '8000'],
      {
        cwd: repoRoot,
        detached: true,
        windowsHide: true,
        stdio: ['ignore', outFd, errFd],
      }
    );
    child.unref();
  } catch (err) {
    console.warn('[MotoBuddy AI] Could not auto-start Python AI service:', err?.message || err);
    return;
  }

  const deadline = Date.now() + 12000;
  while (Date.now() < deadline) {
    await new Promise((r) => setTimeout(r, 400));
    if (await isHealthy()) {
      console.log('[MotoBuddy AI] Auto-started in background at http://127.0.0.1:8000');
      return;
    }
  }

  console.warn('[MotoBuddy AI] Background startup still initializing (see backend/ai_service/ai_service.err.log).');
}

await main();
