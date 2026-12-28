const test = require('node:test');
const assert = require('node:assert');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const http = require('node:http');
const { main, PAUSE_MS } = require('../regen-alarm/regen-alarm.js');

// Lokaler Ersatz für Wetterdienst (GET) und ntfy (POST)
async function aufbau(t) {
  const s = { mm: 0, ntfyStatus: 200, posts: [] };
  const srv = http.createServer((req, res) => {
    if (req.method === 'GET') return res.end(JSON.stringify({ current: { precipitation: s.mm } }));
    let body = '';
    req.on('data', (d) => (body += d));
    req.on('end', () => {
      if (s.ntfyStatus === 200) s.posts.push(JSON.parse(body));
      res.statusCode = s.ntfyStatus;
      res.end();
    });
  });
  await new Promise((r) => srv.listen(0, '127.0.0.1', r));
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'regen-'));
  t.after(() => {
    srv.closeAllConnections();
    srv.close();
    fs.rmSync(dir, { recursive: true });
  });
  const url = `http://127.0.0.1:${srv.address().port}/`;
  s.env = { NTFY_TOPIC: 'thema', NTFY_SERVER: url, WETTER_API: url, STATE_FILE: path.join(dir, 'state.json') };
  return s;
}

const T0 = 1_800_000_000_000;

test('Regen-Alarm: meldet nur den Beginn, nach langer Trockenheit erneut', async (t) => {
  const s = await aufbau(t);
  const lauf = async (mm, now) => {
    s.mm = mm;
    await main(s.env, now);
    return s.posts.length;
  };
  const min = 60_000;
  assert.strictEqual(await lauf(0, T0), 0);
  assert.strictEqual(await lauf(0.4, T0 + 15 * min), 1);
  assert.strictEqual(s.posts[0].topic, 'thema');
  assert.match(s.posts[0].title, /Regen in Coma-ruga/);
  assert.strictEqual(await lauf(1.2, T0 + 30 * min), 1); // regnet weiter
  assert.strictEqual(await lauf(0, T0 + 45 * min), 1);
  assert.strictEqual(await lauf(0.3, T0 + 60 * min), 1); // kurze Pause
  assert.strictEqual(await lauf(0.3, T0 + 60 * min + PAUSE_MS), 2);
});

test('Regen-Alarm: fehlgeschlagenes Senden wird beim nächsten Lauf nachgeholt', async (t) => {
  const s = await aufbau(t);
  s.mm = 1;
  s.ntfyStatus = 429;
  await assert.rejects(main(s.env, T0), /429/);
  s.ntfyStatus = 200;
  await main(s.env, T0 + 1);
  assert.strictEqual(s.posts.length, 1);
});

test('Regen-Alarm: Testnachricht auch bei trockenem Wetter, ohne Zustand zu ändern', async (t) => {
  const s = await aufbau(t);
  await main({ ...s.env, TEST_NACHRICHT: 'true' }, T0);
  assert.strictEqual(s.posts.length, 1);
  assert.strictEqual(fs.existsSync(s.env.STATE_FILE), false);
});

test('Regen-Alarm: ungültige Wetterdaten sind ein Fehler', async (t) => {
  const s = await aufbau(t);
  s.mm = null;
  await assert.rejects(main(s.env, T0), /keinen Niederschlagswert/);
});
