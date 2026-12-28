const test = require('node:test');
const assert = require('node:assert');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const http = require('node:http');
const { main, PAUSE_MS } = require('../regen-alarm/regen-alarm.js');

// Lokaler Ersatz für Wetterdienst (GET) und ntfy (POST)
async function aufbau(t) {
  const s = { mm: 0, meteoStatus: 200, owm: { weather: [] }, owmStatus: 200, owmUrls: [], ntfyStatus: 200, posts: [] };
  const srv = http.createServer((req, res) => {
    if (req.url.startsWith('/owm')) {
      s.owmUrls.push(req.url);
      res.statusCode = s.owmStatus;
      return res.end(JSON.stringify(s.owm));
    }
    if (req.method === 'GET') res.statusCode = s.meteoStatus;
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
  s.env = { NTFY_TOPIC: 'thema', NTFY_SERVER: url, WETTER_API: url, OPENWEATHER_API: `${url}owm`, STATE_FILE: path.join(dir, 'state.json') };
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

test('Regen-Alarm: OpenWeatherMap springt nur ein, wenn Open-Meteo ausfällt', async (t) => {
  const s = await aufbau(t);
  const env = { ...s.env, OPENWEATHER_API_KEY: 'k1' };
  await main(env, T0);
  assert.strictEqual(s.owmUrls.length, 0);

  s.meteoStatus = 429;
  await main(env, T0); // trocken: kein rain-Feld
  assert.strictEqual(s.owmUrls.length, 1);
  assert.match(s.owmUrls[0], /appid=k1/);
  assert.strictEqual(s.posts.length, 0);

  s.owm.rain = { '1h': 0.2 }; // unter 0,1 mm in 15 Minuten
  await main(env, T0);
  assert.strictEqual(s.posts.length, 0);

  s.owm.rain = { '1h': 1.5 };
  await main(env, T0);
  assert.match(s.posts[0].message, /1.5 mm pro Stunde, OpenWeatherMap/);
});

test('Regen-Alarm: Ausfall ohne Schlüssel oder beider Quellen ist ein Fehler', async (t) => {
  const s = await aufbau(t);
  s.meteoStatus = 429;
  await assert.rejects(main(s.env, T0), /Open-Meteo.*429/);
  s.owmStatus = 401;
  await assert.rejects(main({ ...s.env, OPENWEATHER_API_KEY: 'k1' }, T0), /OpenWeatherMap.*401/);
});

test('Regen-Alarm: Testnachricht nennt einen abgelehnten Schlüssel', async (t) => {
  const s = await aufbau(t);
  s.owmStatus = 401;
  await main({ ...s.env, OPENWEATHER_API_KEY: 'k1', TEST_NACHRICHT: 'true' }, T0);
  assert.match(s.posts[0].message, /OpenWeatherMap antwortet mit HTTP 401/);
});
