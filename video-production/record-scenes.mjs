import fs from 'node:fs';
import path from 'node:path';
import { chromium } from 'playwright';

const ROOT = 'd:/Product Expense and Budget Manager/video-production';
const CREDS_PATH = path.join(ROOT, '.demo-creds.json');
const RAW_DIR = path.join(ROOT, 'recordings', 'raw');
const CLIPS_DIR = path.join(ROOT, 'recordings');

fs.mkdirSync(RAW_DIR, { recursive: true });
fs.mkdirSync(CLIPS_DIR, { recursive: true });

const creds = JSON.parse(fs.readFileSync(CREDS_PATH, 'utf8'));
const BASE_URL = creds.baseUrl || 'https://expense-manager-web-steel.vercel.app';

const CHROME_PATH = 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe';

async function injectCursor(page) {
  await page.addInitScript(() => {
    window.addEventListener('DOMContentLoaded', () => {
      if (document.getElementById('__promo_cursor')) return;
      const style = document.createElement('style');
      style.textContent = `
        #__promo_cursor {
          position: fixed;
          width: 24px;
          height: 24px;
          border-radius: 9999px;
          border: 2.5px solid #38bdf8;
          background: rgba(56, 189, 248, 0.18);
          box-shadow: 0 0 18px rgba(56, 189, 248, 0.65), 0 0 36px rgba(139, 92, 246, 0.35);
          pointer-events: none;
          z-index: 2147483647;
          transform: translate(-50%, -50%);
          transition: width 140ms ease, height 140ms ease, background 140ms ease;
          left: -100px;
          top: -100px;
        }
        #__promo_cursor.clicking {
          width: 36px;
          height: 36px;
          background: rgba(139, 92, 246, 0.35);
          border-color: #a78bfa;
        }
        * { scrollbar-width: none !important; }
        *::-webkit-scrollbar { display: none !important; }
      `;
      document.head.appendChild(style);
      const el = document.createElement('div');
      el.id = '__promo_cursor';
      document.body.appendChild(el);
      window.__movePromoCursor = (x, y) => {
        el.style.left = x + 'px';
        el.style.top = y + 'px';
      };
      window.__clickPromoCursor = () => {
        el.classList.add('clicking');
        setTimeout(() => el.classList.remove('clicking'), 200);
      };
    });
  });
}

let curX = 960;
let curY = 540;

async function smoothMove(page, targetX, targetY, steps = 28) {
  const startX = curX;
  const startY = curY;
  for (let i = 1; i <= steps; i++) {
    const t = i / steps;
    const ease = t < 0.5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2;
    const x = startX + (targetX - startX) * ease;
    const y = startY + (targetY - startY) * ease;
    await page.mouse.move(x, y);
    await page.evaluate(([cx, cy]) => window.__movePromoCursor?.(cx, cy), [x, y]).catch(() => {});
    await page.waitForTimeout(16);
  }
  curX = targetX;
  curY = targetY;
}

async function smoothClick(page, locator) {
  const box = await locator.boundingBox();
  if (!box) throw new Error('Element not visible for smoothClick');
  const x = box.x + box.width / 2;
  const y = box.y + box.height / 2;
  await smoothMove(page, x, y, 24);
  await page.evaluate(() => window.__clickPromoCursor?.()).catch(() => {});
  await page.mouse.click(x, y);
  await page.waitForTimeout(350);
}

async function smoothType(page, locator, text, delay = 45) {
  await smoothClick(page, locator);
  await locator.fill('');
  await page.keyboard.type(text, { delay });
  await page.waitForTimeout(250);
}

async function smoothScroll(page, deltaY, steps = 25) {
  const perStep = deltaY / steps;
  for (let i = 0; i < steps; i++) {
    await page.mouse.wheel(0, perStep);
    await page.waitForTimeout(22);
  }
}

async function recordClip(name, fn) {
  const t0 = Date.now();
  const context = await browser.newContext({
    viewport: { width: 1920, height: 1080 },
    deviceScaleFactor: 1,
    recordVideo: { dir: RAW_DIR, size: { width: 1920, height: 1080 } },
  });
  const page = await context.newPage();
  await injectCursor(page);
  const video = page.video();
  try {
    await fn(page, t0);
  } finally {
    await context.close();
  }
  const srcPath = await video.path();
  const destPath = path.join(CLIPS_DIR, `${name}.webm`);
  if (fs.existsSync(destPath)) fs.unlinkSync(destPath);
  fs.renameSync(srcPath, destPath);
  console.log(`RECORDED ${name} -> ${destPath}`);
}

async function loginToApp(page, t0, name) {
  await page.goto(`${BASE_URL}/login`, { waitUntil: 'networkidle' });
  await page.locator('input[type="email"]').fill(creds.email);
  await page.locator('input[type="password"]').fill(creds.password);
  await page.locator('button[type="submit"]').click();
  await page.waitForURL('**/dashboard', { timeout: 30000 });
  await page.waitForSelector('text=Financial Health Score', { timeout: 20000 });
  console.log(`LOGIN_DONE_MS ${name} ${Date.now() - t0}`);
  await page.waitForTimeout(1200);
}

const browser = await chromium.launch({
  executablePath: CHROME_PATH,
  headless: true,
  args: ['--window-size=1920,1080', '--disable-blink-features=AutomationControlled'],
});

try {
  // CLIP 1 & 2 already recorded; record remaining Clips 3, 4, 5
  if (!fs.existsSync(path.join(CLIPS_DIR, 'scene2_dashboard.webm'))) {
    await recordClip('scene2_dashboard', async (page, t0) => {
      await loginToApp(page, t0, 'scene2_dashboard');
      await smoothMove(page, 460, 210, 20);
      await page.waitForTimeout(1200);
      await smoothMove(page, 820, 210, 22);
      await page.waitForTimeout(900);
      await smoothMove(page, 1180, 210, 22);
      await page.waitForTimeout(900);
      await smoothMove(page, 1540, 210, 22);
      await page.waitForTimeout(1400);
      await smoothScroll(page, 420, 30);
      await smoothMove(page, 620, 620, 25);
      await page.waitForTimeout(1800);
      await smoothMove(page, 1340, 620, 25);
      await page.waitForTimeout(1800);
      await smoothScroll(page, -420, 25);
      await page.waitForTimeout(1000);
    });
  }

  // CLIP 3: Scene 4 - Budgets, Savings Goals, Recurring, Bill Reminders
  await recordClip('scene4_planning', async (page, t0) => {
    await loginToApp(page, t0, 'scene4_planning');
    await smoothClick(page, page.locator('aside a[href="/budgets"]').first());
    await page.waitForSelector('text=Budgets for', { timeout: 15000 }).catch(() => {});
    await page.waitForTimeout(2600);
    await smoothMove(page, 850, 520, 24);
    await page.waitForTimeout(1200);

    await smoothClick(page, page.locator('aside a[href="/goals"]').first());
    await page.waitForSelector('text=Emergency Reserve', { timeout: 15000 }).catch(() => {});
    await smoothMove(page, 880, 480, 24);
    await page.waitForTimeout(2600);

    await smoothClick(page, page.locator('aside a[href="/recurring"]').first());
    await page.waitForSelector('text=Monthly Salary Deposit', { timeout: 15000 }).catch(() => {});
    await page.waitForTimeout(2200);

    await smoothClick(page, page.locator('aside a[href="/bills"]').first());
    await page.waitForSelector('text=Cloud Hosting', { timeout: 15000 }).catch(() => {});
    await page.waitForTimeout(2600);
  });

  // CLIP 4: Scene 5 - Reports, Charts, CSV & PDF Export
  await recordClip('scene5_reports', async (page, t0) => {
    await loginToApp(page, t0, 'scene5_reports');
    await smoothClick(page, page.locator('aside a[href="/reports"]').first());
    await page.waitForSelector('text=Reports & Exports', { timeout: 15000 }).catch(() => {});
    await page.waitForTimeout(1800);
    await smoothMove(page, 720, 520, 25);
    await page.waitForTimeout(1800);
    await smoothMove(page, 1320, 520, 25);
    await page.waitForTimeout(1800);
    const csvBtn = page.getByRole('button', { name: /CSV/i }).first();
    if (await csvBtn.isVisible().catch(() => false)) {
      await smoothMove(page, 400, 260, 20);
      await smoothClick(page, csvBtn);
      await page.waitForTimeout(1200);
    }
    const pdfBtn = page.getByRole('button', { name: /PDF/i }).first();
    if (await pdfBtn.isVisible().catch(() => false)) {
      await smoothClick(page, pdfBtn);
      await page.waitForTimeout(1400);
    }
  });

  // CLIP 5: Scene 6 - Login Showcase (masked) & Account Settings
  await recordClip('scene6_auth_settings', async (page) => {
    await page.goto(`${BASE_URL}/login`, { waitUntil: 'networkidle' });
    await page.waitForTimeout(1200);
    await smoothType(page, page.locator('input[type="email"]'), 'alex.rivera@example.com', 45);
    await smoothType(page, page.locator('input[type="password"]'), 'DemoPassword123', 45);
    await page.waitForTimeout(900);

    // Log in with actual demo creds silently in background for Settings showcase
    await page.locator('input[type="email"]').fill(creds.email);
    await page.locator('input[type="password"]').fill(creds.password);
    await smoothClick(page, page.locator('button[type="submit"]'));
    await page.waitForURL('**/dashboard', { timeout: 30000 });
    await page.waitForTimeout(900);

    await smoothClick(page, page.locator('aside a[href="/settings"]').first());
    await page.waitForSelector('text=Preferences', { timeout: 15000 }).catch(() => {});
    await smoothMove(page, 760, 340, 24);
    await page.waitForTimeout(2400);
  });
} finally {
  await browser.close();
}
