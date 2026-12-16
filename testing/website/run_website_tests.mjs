import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';

const websiteDir = path.resolve(import.meta.dirname);
const reportsDir = path.join(websiteDir, 'reports');
fs.mkdirSync(reportsDir, { recursive: true });

const started = Date.now();
const npxCmd = process.platform === 'win32' ? 'npx.cmd' : 'npx';
const res = spawnSync(npxCmd, ['playwright', 'test'], {
  cwd: websiteDir,
  stdio: 'inherit',
  shell: process.platform === 'win32',
});
const durationSeconds = Number(((Date.now() - started) / 1000).toFixed(2));

const rawJsonPath = path.join(reportsDir, 'playwright-results.json');
const cases = [];

function walkSuites(suite) {
  for (const spec of suite.specs || []) {
    for (const t of spec.tests || []) {
      const last = (t.results || []).at(-1);
      const st = last?.status || 'skipped';
      const mapped = st === 'passed' ? 'Passed' : st === 'skipped' ? 'Blocked' : 'Failed';
      cases.push({
        name: spec.title,
        file: suite.title || spec.file || '',
        status: mapped,
        durationMs: last?.duration ?? 0,
        error: last?.error?.message || '',
        executionType: 'Automated',
      });
    }
  }
  for (const child of suite.suites || []) {
    walkSuites(child);
  }
}

if (fs.existsSync(rawJsonPath)) {
  const parsed = JSON.parse(fs.readFileSync(rawJsonPath, 'utf8'));
  for (const s of parsed.suites || []) {
    walkSuites(s);
  }
}

const passed = cases.filter((c) => c.status === 'Passed').length;
const failed = cases.filter((c) => c.status === 'Failed').length;
const blocked = cases.filter((c) => c.status === 'Blocked').length;
const executed = passed + failed;
const passPercentageOfExecuted = executed > 0 ? Number(((passed / executed) * 100).toFixed(2)) : 0;

const summary = {
  suite: 'Website Automation (Playwright)',
  timestampUtc: new Date().toISOString(),
  durationSeconds,
  totalAutomatedChecks: cases.length,
  executed,
  passed,
  failed,
  blockedOrSkipped: blocked,
  passPercentageOfExecuted,
  manualCatalogCases: 300,
  exitCode: res.status ?? 1,
  cases,
};

fs.writeFileSync(path.join(reportsDir, 'website_summary.json'), JSON.stringify(summary, null, 2));

const csvLines = ['name,file,status,durationMs,executionType,error'];
for (const c of cases) {
  const esc = (v) => `"${String(v ?? '').replace(/"/g, '""').replace(/[\r\n]+/g, ' ')}"`;
  csvLines.push([esc(c.name), esc(c.file), esc(c.status), c.durationMs, esc(c.executionType), esc(c.error)].join(','));
}
fs.writeFileSync(path.join(reportsDir, 'website_results.csv'), csvLines.join('\n'));

process.exit(res.status ?? 1);
