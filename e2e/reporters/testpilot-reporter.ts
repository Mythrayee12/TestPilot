import type { FullResult, Reporter, TestCase, TestResult } from '@playwright/test/reporter';

interface MappedResult {
  caseKey: string;
  status: 'PASS' | 'FAIL' | 'SKIPPED' | 'BLOCKED';
  actualResult?: string;
  durationMs: number;
}

/**
 * Custom Playwright reporter that posts execution results directly to TestPilot's
 * idempotent POST /api/v1/automation/runs endpoint when TESTPILOT_API_KEY is configured.
 * Tag test titles with `@PROJECT-TC-001` to map them automatically.
 */
class TestPilotReporter implements Reporter {
  private readonly results: MappedResult[] = [];
  private readonly caseKeyPattern = /@([A-Z][A-Z0-9]+-TC-\d+)/;

  onTestEnd(test: TestCase, result: TestResult): void {
    const match = test.title.match(this.caseKeyPattern);
    if (!match) return;

    const status =
      result.status === 'passed'
        ? 'PASS'
        : result.status === 'skipped'
          ? 'SKIPPED'
          : 'FAIL';

    this.results.push({
      caseKey: match[1],
      status,
      actualResult: result.error?.message?.slice(0, 500),
      durationMs: Math.round(result.duration),
    });
  }

  async onEnd(_fullResult: FullResult): Promise<void> {
    const apiKey = process.env.TESTPILOT_API_KEY;
    const projectKey = process.env.TESTPILOT_PROJECT_KEY;
    const apiUrl = process.env.TESTPILOT_API_URL || 'http://localhost:8080';

    if (!apiKey || !projectKey || this.results.length === 0) {
      return;
    }

    const externalRunId = process.env.GITHUB_RUN_ID
      ? `gh-${process.env.GITHUB_RUN_ID}-${process.env.GITHUB_RUN_ATTEMPT || 1}`
      : `local-${Date.now()}`;

    const res = await fetch(`${apiUrl}/api/v1/automation/runs`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-API-Key': apiKey,
      },
      body: JSON.stringify({
        projectKey,
        externalRunId,
        sourceFramework: 'PLAYWRIGHT',
        branch: process.env.GITHUB_REF_NAME || 'local',
        commitSha: process.env.GITHUB_SHA,
        environment: process.env.TEST_ENV || 'ci',
        results: this.results,
      }),
    });

    if (!res.ok) {
      const body = await res.text();
      console.error(`[TestPilotReporter] Upload failed (${res.status}): ${body}`);
    } else {
      console.log(`[TestPilotReporter] Reported ${this.results.length} Playwright results to TestPilot.`);
    }
  }
}

export default TestPilotReporter;
