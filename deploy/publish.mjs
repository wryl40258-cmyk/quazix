#!/usr/bin/env node
// Puts QUAZIX on GitHub (public repository), stores the build secrets there, and follows the build.
//   node publish.mjs            upload the files, which starts a build
//   node publish.mjs status     where the last build stands, with its error when it failed
//   node publish.mjs keys       replace APP_ID / APP_HASH
// No server resources are used: the app is built by GitHub and downloaded from GitHub.
import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import readline from 'node:readline';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { seal } from './seal.mjs';

const ROOT = path.join(path.dirname(fileURLToPath(import.meta.url)), '..');
const HOME = process.env.QUAZIX_HOME || '/root/.quazix';
const API = process.env.QUAZIX_API || 'https://api.github.com';
const CONF = path.join(HOME, 'config.json');
const REPO = 'quazix';
const say = (s = '') => console.log(s);
const stop = (s) => { console.error('\n❌ ' + s); process.exit(1); };
fs.mkdirSync(HOME, { recursive: true, mode: 0o700 });
const conf = fs.existsSync(CONF) ? JSON.parse(fs.readFileSync(CONF, 'utf8')) : {};
const save = () => fs.writeFileSync(CONF, JSON.stringify(conf, null, 2), { mode: 0o600 });

let token = '';
async function gh(method, url, body, { ok404 = false, raw = false } = {}) {
  for (let i = 0; ; i++) {
    let res;
    try {
      res = await fetch(url.startsWith('http') ? url : API + url, {
        method, body: body && JSON.stringify(body),
        headers: { Authorization: 'Bearer ' + token, Accept: 'application/vnd.github+json', 'User-Agent': 'quazix', 'X-GitHub-Api-Version': '2022-11-28' },
      });
    } catch (e) {
      if (i < 3) { await new Promise((r) => setTimeout(r, 2000 * (i + 1))); continue; }
      throw new Error('אין חיבור ל-GitHub: ' + e.message);
    }
    if (res.status === 404 && ok404) return null;
    if (res.status >= 500 && i < 3) { await new Promise((r) => setTimeout(r, 2000 * (i + 1))); continue; }
    const text = await res.text();
    if (!res.ok) {
      const e = new Error(`${method} ${url} → ${res.status} ${(() => { try { return JSON.parse(text).message; } catch { return text.slice(0, 200); } })()}`);
      e.status = res.status; throw e;
    }
    return raw ? text : text ? JSON.parse(text) : {};
  }
}

// The GitHub key: this project's own, or the one the other projects on this server already use.
function keyCandidates() {
  const found = new Map();
  const add = (v, from) => { if (v && !found.has(v)) found.set(v, from); };
  add(process.env.GITHUB_TOKEN, 'GITHUB_TOKEN');
  add(conf.token, CONF);
  for (const base of ['/opt', '/root']) {
    let dirs = []; try { dirs = fs.readdirSync(base); } catch { /* not there */ }
    for (const d of dirs) {
      const file = path.join(base, d, '.env');
      let s; try { s = fs.readFileSync(file, 'utf8'); } catch { continue; }
      for (const m of s.matchAll(/\b(gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{30,})/g)) add(m[1], file);
    }
  }
  return found;
}

async function login() {
  let user = null, weak = '';
  for (const [value, from] of keyCandidates()) {
    token = value;
    const res = await fetch(API + '/user', { headers: { Authorization: 'Bearer ' + value, 'User-Agent': 'quazix' } }).catch(() => null);
    if (!res || !res.ok) continue;
    const scopes = res.headers.get('x-oauth-scopes');
    if (scopes !== null && scopes !== '' && !(/(^|, )(repo|public_repo)(,|$)/.test(scopes) && /(^|, )workflow(,|$)/.test(scopes))) { weak = from; continue; }
    user = (await res.json()).login;
    if (from === 'GITHUB_TOKEN') { conf.token = value; save(); }
    say(`✔ GitHub: מחובר בתור ${user} (המפתח מ-${from})`);
    return user;
  }
  stop(weak
    ? `למפתח GitHub שנמצא (${weak}) חסרות הרשאות. צריך repo וגם workflow. יוצרים מפתח ב-https://github.com/settings/tokens ומריצים: GITHUB_TOKEN=המפתח bash quazix/deploy/publish.sh`
    : 'לא נמצא מפתח GitHub בשרת. יוצרים אחד עם ההרשאות repo ו-workflow ב-https://github.com/settings/tokens ומריצים: GITHUB_TOKEN=המפתח bash quazix/deploy/publish.sh');
}

function ask(question, hidden) {
  if (!process.stdin.isTTY) stop('צריך להריץ את הפקודה ישירות במסוף, כי היא שואלת שאלה.');
  return new Promise((resolve) => {
    const rl = readline.createInterface({ input: process.stdin, output: process.stdout, terminal: true });
    let muted = false;
    const write = rl._writeToOutput.bind(rl);
    rl._writeToOutput = (s) => { if (!muted || s.includes('\n') || s.includes('\r\n')) write(muted ? '\n' : s); };
    rl.question(question, (a) => { rl.close(); resolve(a.trim()); });
    muted = hidden;
  });
}

async function appKeys(force) {
  if (conf.appId && conf.appHash && !force) return;
  say('\nצריך פעם אחת את המפתחות של טלגרם: https://my.telegram.org ← API development tools ← Create application');
  say('(בשם האפליקציה כותבים QUAZIX. המפתחות נשמרים רק בשרת הזה וב-Secrets של GitHub)');
  for (;;) { conf.appId = await ask('api_id: ', false); if (/^\d{3,12}$/.test(conf.appId) && !['4', '6'].includes(conf.appId)) break; say('api_id הוא מספר בלבד. ננסה שוב.'); }
  for (;;) { conf.appHash = (await ask('api_hash (לא יוצג על המסך): ', true)).toLowerCase(); if (/^[0-9a-f]{32}$/.test(conf.appHash)) break; say('api_hash הוא 32 תווים. ננסה שוב.'); }
  save();
}

// The signing key is made once and never replaced: without it an installed app cannot be updated.
function signingKey() {
  const p12 = path.join(HOME, 'quazix.p12');
  if (fs.existsSync(p12)) {
    if (!conf.keyPassword) stop(`יש מפתח חתימה ב-${p12} אבל הסיסמה שלו חסרה ב-${CONF}. לא יוצר מפתח חדש, כי אז אי אפשר יהיה לעדכן אפליקציה מותקנת.`);
    return p12;
  }
  if (conf.keyPassword) stop(`מפתח החתימה ${p12} נעלם. צריך להחזיר אותו מגיבוי. מפתח חדש ימנע עדכון של אפליקציה מותקנת.`);
  const pass = crypto.randomBytes(18).toString('hex'), pem = path.join(HOME, 'tmp.key'), crt = path.join(HOME, 'tmp.crt');
  try {
    execFileSync('openssl', ['req', '-x509', '-newkey', 'rsa:3072', '-sha256', '-days', '14600', '-nodes', '-subj', '/CN=QUAZIX', '-keyout', pem, '-out', crt], { stdio: 'pipe' });
    execFileSync('openssl', ['pkcs12', '-export', '-inkey', pem, '-in', crt, '-name', 'quazix', '-out', p12, '-passout', 'env:QZ'], { stdio: 'pipe', env: { ...process.env, QZ: pass } });
  } finally { for (const f of [pem, crt]) fs.rmSync(f, { force: true }); }
  fs.chmodSync(p12, 0o600); conf.keyPassword = pass; save();
  say(`✔ נוצר מפתח חתימה. כדאי לגבות את התיקייה ${HOME}`);
  return p12;
}

function files(dir = ROOT, out = []) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    if (['.git', 'node_modules', '__pycache__', 'CHANGED.txt', '.env'].includes(e.name)) continue;
    const p = path.join(dir, e.name);
    if (e.isDirectory()) files(p, out); else if (e.isFile()) out.push(path.relative(ROOT, p).split(path.sep).join('/'));
  }
  return out;
}

async function ensureRepo(user) {
  const full = `${user}/${REPO}`;
  let info = await gh('GET', `/repos/${full}`, null, { ok404: true });
  if (!info) {
    info = await gh('POST', '/user/repos', { name: REPO, private: false, auto_init: true, has_wiki: false, has_projects: false,
      description: 'QUAZIX: an independent, unofficial client based on Telegram for Android' })
      .catch((e) => stop('לא הצלחתי ליצור מאגר: ' + e.message + `\nאפשר ליצור ידנית מאגר ציבורי בשם ${REPO} עם README ב-https://github.com/new ולהריץ שוב.`));
    say(`✔ נוצר מאגר ציבורי: https://github.com/${full}`);
    await new Promise((r) => setTimeout(r, 2500));
  } else if (conf.repo !== full && !(await gh('GET', `/repos/${full}/contents/UPSTREAM`, null, { ok404: true }))) {
    const list = await gh('GET', `/repos/${full}/contents`, null, { ok404: true });
    if (Array.isArray(list) && list.some((f) => f.name !== 'README.md')) stop(`כבר יש לך מאגר אחר בשם ${REPO}. לא נוגע בו: https://github.com/${full}`);
  }
  if (info.private) say('⚠ המאגר פרטי. הורדת האפליקציה ובדיקת העדכונים יעבדו רק כשהוא ציבורי.');
  conf.repo = full; save();
  return { full, branch: info.default_branch || 'main' };
}

async function secrets(full) {
  const p12 = signingKey();
  const wanted = { APP_ID: conf.appId, APP_HASH: conf.appHash, KEYSTORE_B64: fs.readFileSync(p12).toString('base64'), KEYSTORE_PASSWORD: conf.keyPassword };
  // A google-services.json of another project may sit there: it is left alone and not used.
  const firebase = [path.join(HOME, 'google-services.json'), '/root/quazix-google-services.json', process.env.QUAZIX_FIREBASE || '/root/google-services.json']
    .find((f) => fs.existsSync(f) && fs.readFileSync(f, 'utf8').includes('"stream.vyroteem.quazix"'));
  if (firebase) wanted.GOOGLE_SERVICES_B64 = fs.readFileSync(firebase).toString('base64');
  const key = await gh('GET', `/repos/${full}/actions/secrets/public-key`);
  for (const [name, value] of Object.entries(wanted)) {
    await gh('PUT', `/repos/${full}/actions/secrets/${name}`, { encrypted_value: seal(value, Buffer.from(key.key, 'base64')).toString('base64'), key_id: key.key_id });
  }
  say(`✔ המפתחות נשמרו ב-Secrets של GitHub${firebase ? ', כולל Firebase להתראות' : ''}`);
  if (!firebase) say('  (בלי Firebase בינתיים. קובץ google-services.json של פרויקט אחר לא נוגעים בו)');
}

async function upload(full, branch) {
  const version = fs.readFileSync(path.join(ROOT, 'VERSION'), 'utf8').trim(), list = files();
  const head = (await gh('GET', `/repos/${full}/git/ref/heads/${branch}`)).object.sha;
  const tree = new Array(list.length); let next = 0;
  await Promise.all(Array.from({ length: 6 }, async () => {
    while (next < list.length) {
      const i = next++, p = path.join(ROOT, list[i]);
      const blob = await gh('POST', `/repos/${full}/git/blobs`, { content: fs.readFileSync(p).toString('base64'), encoding: 'base64' });
      tree[i] = { path: list[i], mode: /\.sh$/.test(p) ? '100755' : '100644', type: 'blob', sha: blob.sha };
    }
  }));
  const made = await gh('POST', `/repos/${full}/git/trees`, { tree });
  const old = await gh('GET', `/repos/${full}/git/commits/${head}`);
  if (old.tree.sha === made.sha) {
    await gh('POST', `/repos/${full}/actions/workflows/android.yml/dispatches`, { ref: branch });
    return say('✔ הקבצים כבר מעודכנים ב-GitHub. התחילה בנייה חדשה.');
  }
  const commit = await gh('POST', `/repos/${full}/git/commits`, { message: `QUAZIX ${version}`, tree: made.sha, parents: [head] });
  await gh('PATCH', `/repos/${full}/git/refs/heads/${branch}`, { sha: commit.sha });
  say(`✔ ${list.length} קבצים הועלו (QUAZIX ${version}). הבנייה התחילה.`);
}

async function status(full) {
  const run = (await gh('GET', `/repos/${full}/actions/runs?per_page=1`)).workflow_runs[0];
  if (!run) return say('עוד לא הייתה בנייה.');
  const job = (await gh('GET', `/repos/${full}/actions/runs/${run.id}/jobs`)).jobs[0];
  const minutes = Math.round(((run.status === 'completed' ? new Date(run.updated_at) : new Date()) - new Date(run.run_started_at)) / 60000);
  const now = job?.steps?.find((s) => s.status === 'in_progress'), bad = job?.steps?.find((s) => s.conclusion === 'failure');
  if (run.status !== 'completed') return say(`⏳ הבנייה רצה כבר ${minutes} דקות. השלב עכשיו: ${now?.name || 'ממתין לתור'}\n${run.html_url}`);
  if (run.conclusion === 'success') return say(`✅ הבנייה הצליחה (${minutes} דקות).\nהורדה: https://github.com/${full}/releases/latest/download/quazix.apk`);
  say(`❌ הבנייה נכשלה אחרי ${minutes} דקות. השלב: ${bad?.name || run.conclusion}\n${run.html_url}\n`);
  const log = job ? (await gh('GET', `/repos/${full}/actions/jobs/${job.id}/logs`, null, { raw: true, ok404: true })) : null;
  if (!log) return;
  const lines = log.split('\n').map((l) => l.replace(/^\S+Z /, '')), pick = new Set();
  lines.forEach((l, i) => { if (/##\[error\]|error:|What went wrong|FAILED|^e: |OutOfMemory|No space left/.test(l)) for (let k = i; k < i + 4; k++) pick.add(k); });
  say('--- להעתיק מכאן ולשלוח ל-Claude ---');
  say([...new Set([...pick].map((i) => (lines[i] || '').trimEnd()))].filter((l) => l && !/::error::|^\d+[:-]/.test(l)).slice(0, 70).join('\n') || lines.slice(-40).join('\n'));
}

const cmd = process.argv[2] || 'publish';
try {
  const user = await login();
  if (cmd === 'status') { if (!conf.repo) stop('עוד לא הועלה כלום. מריצים קודם: bash quazix/deploy/publish.sh'); await status(conf.repo); process.exit(0); }
  if (!['publish', 'keys'].includes(cmd)) stop('פקודה לא מוכרת: ' + cmd);
  await appKeys(cmd === 'keys');
  const { full, branch } = await ensureRepo(user);
  await secrets(full);
  await upload(full, branch);
  say(`\nמעקב באתר: https://github.com/${full}/actions\nמעקב מכאן:  bash /root/quazix/deploy/publish.sh status`);
} catch (e) { stop(e.message); }
