import { chromium } from 'playwright';
import { writeFileSync } from 'node:fs';

/**
 * Playwright URL Discovery Crawler for TestPilot.
 *
 * Usage:
 *   node discover.mjs http://localhost:3000 [maxPages=10] [outputFile=discovered-app-map.json]
 *
 * Outputs a JSON payload compatible with TestPilot:
 *   Test Cases -> Generate Workflows -> URL Crawl Map
 */
const startUrl = process.argv[2] || 'http://localhost:3000';
const maxPages = Math.min(50, Math.max(1, Number(process.argv[3]) || 10));
const outFile = process.argv[4] || 'discovered-app-map.json';

const origin = new URL(startUrl).origin;
const visited = new Set();
const queue = [startUrl];
const pages = [];

const browser = await chromium.launch({ headless: true });
try {
  const page = await browser.newPage({ viewport: { width: 1440, height: 900 } });

  while (queue.length > 0 && pages.length < maxPages) {
    const url = queue.shift();
    if (!url || visited.has(url)) continue;
    visited.add(url);

    try {
      await page.goto(url, { waitUntil: 'networkidle', timeout: 15000 });
      await page.waitForTimeout(400);
    } catch {
      continue;
    }

    const info = await page.evaluate((baseOrigin) => {
      const title =
        document.querySelector('h1')?.textContent?.trim() ||
        document.title?.trim() ||
        location.pathname;

      const forms = Array.from(document.querySelectorAll('form')).map((form, i) => {
        const fields = Array.from(form.querySelectorAll('input, textarea, select'))
          .filter((el) => el.getAttribute('type') !== 'hidden')
          .map(
            (el) =>
              el.getAttribute('name') ||
              el.getAttribute('placeholder') ||
              el.getAttribute('aria-label') ||
              el.getAttribute('id') ||
              el.tagName.toLowerCase()
          );
        const name =
          form.getAttribute('aria-label') ||
          form.getAttribute('name') ||
          form.querySelector('button[type="submit"]')?.textContent?.trim() ||
          `Form ${i + 1}`;
        return { name, fields: Array.from(new Set(fields)).slice(0, 12) };
      });

      const buttons = Array.from(
        new Set(
          Array.from(document.querySelectorAll('button'))
            .map((b) => b.textContent?.trim() || b.getAttribute('aria-label') || '')
            .filter((t) => t.length > 0 && t.length <= 40)
        )
      ).slice(0, 12);

      const links = Array.from(
        new Set(
          Array.from(document.querySelectorAll('a[href]'))
            .map((a) => {
              try {
                const u = new URL(a.getAttribute('href'), location.href);
                if (u.origin !== baseOrigin) return null;
                u.hash = '';
                return u.toString();
              } catch {
                return null;
              }
            })
            .filter(Boolean)
        )
      );

      return { title, forms, buttons, links };
    }, origin);

    pages.push({
      url,
      title: info.title,
      forms: info.forms,
      buttons: info.buttons,
    });

    for (const next of info.links) {
      if (!visited.has(next) && !queue.includes(next)) {
        queue.push(next);
      }
    }
  }
} finally {
  await browser.close();
}

const payload = { pages, includeNegativeCases: true, maxPages };
writeFileSync(outFile, JSON.stringify(payload, null, 2));
console.log(`Discovered ${pages.length} page(s) -> ${outFile}`);
