import http from 'node:http';
import { execFile } from 'node:child_process';
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

const PORT = Number(process.env.PORT) || 4100;
const MAX_TIMEOUT_MS = 60000;
const RUNS_ROOT = '/app/.runs';
mkdirSync(RUNS_ROOT, { recursive: true });

function readJson(req) {
  return new Promise((resolve, reject) => {
    let data = '';
    req.on('data', (chunk) => {
      data += chunk;
      if (data.length > 200_000) {
        req.destroy();
        reject(new Error('Payload too large'));
      }
    });
    req.on('end', () => {
      try {
        resolve(JSON.parse(data || '{}'));
      } catch {
        reject(new Error('Invalid JSON'));
      }
    });
    req.on('error', reject);
  });
}

function runPlaywright(script, filename, timeoutMs) {
  return new Promise((resolve) => {
    const dir = mkdtempSync(join(RUNS_ROOT, 'tp-run-'));
    const safeName = (filename || 'test.spec.ts').replace(/[^a-zA-Z0-9._-]/g, '_');
    const filePath = join(dir, safeName.endsWith('.spec.ts') ? safeName : `${safeName}.spec.ts`);
    const configPath = join(dir, 'playwright.config.mjs');

    writeFileSync(filePath, script, 'utf8');
    writeFileSync(
      configPath,
      `export default { testDir: '${dir}', timeout: ${Math.min(timeoutMs, 30000)}, use: { headless: true } };\n`,
      'utf8'
    );

    const startedAt = Date.now();
    execFile(
      'npx',
      ['playwright', 'test', filePath, '--config', configPath, '--reporter=list'],
      { cwd: '/app', timeout: timeoutMs, maxBuffer: 1024 * 1024 },
      (error, stdout, stderr) => {
        const durationMs = Date.now() - startedAt;
        try {
          rmSync(dir, { recursive: true, force: true });
        } catch {}

        const combined = `${stdout || ''}\n${stderr || ''}`.trim().slice(0, 6000);
        if (!error) {
          resolve({ status: 'PASS', durationMs, output: combined, errorMessage: null });
        } else {
          resolve({
            status: 'FAIL',
            durationMs,
            output: combined,
            errorMessage: error.killed ? 'Test execution timed out' : (stderr || error.message || 'Test failed').slice(0, 500),
          });
        }
      }
    );
  });
}

const server = http.createServer(async (req, res) => {
  res.setHeader('Content-Type', 'application/json');

  if (req.method === 'GET' && req.url === '/health') {
    res.writeHead(200);
    res.end(JSON.stringify({ status: 'UP' }));
    return;
  }

  if (req.method === 'POST' && req.url === '/run') {
    try {
      const body = await readJson(req);
      const script = typeof body.script === 'string' ? body.script.trim() : '';
      if (!script) {
        res.writeHead(400);
        res.end(JSON.stringify({ error: 'script is required' }));
        return;
      }
      const timeoutMs = Math.min(MAX_TIMEOUT_MS, Math.max(5000, Number(body.timeoutMs) || 45000));
      const result = await runPlaywright(script, body.filename, timeoutMs);
      res.writeHead(200);
      res.end(JSON.stringify(result));
    } catch (err) {
      res.writeHead(400);
      res.end(JSON.stringify({ error: err.message || 'Invalid request' }));
    }
    return;
  }

  res.writeHead(404);
  res.end(JSON.stringify({ error: 'Not found' }));
});

server.listen(PORT, '0.0.0.0', () => {
  console.log(`TestPilot runner listening on :${PORT}`);
});
