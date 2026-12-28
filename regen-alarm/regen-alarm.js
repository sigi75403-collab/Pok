// Prüft, ob es in Coma-ruga (43880, Tarragona) regnet, und schickt bei
// Regenbeginn eine Push-Nachricht über ntfy. Aufruf: siehe regen-alarm/README.md
const fs = require('node:fs');

const ORT = { name: 'Coma-ruga', lat: 41.18, lon: 1.52 };
const MIN_MM = 0.1; // ab dieser Menge (mm in 15 Minuten) gilt es als Regen
const PAUSE_MS = 2 * 60 * 60 * 1000; // so lange muss es trocken sein, bevor neu gemeldet wird

// Entscheidet anhand von Messwert und altem Zustand. lastRain = Zeitpunkt (ms) des letzten Regens.
function entscheide(mm, state, now) {
  if (mm < MIN_MM) return { melden: false, state };
  const melden = !state.lastRain || now - state.lastRain >= PAUSE_MS;
  return { melden, state: { lastRain: now } };
}

async function holeNiederschlag(apiUrl) {
  const url = `${apiUrl}?latitude=${ORT.lat}&longitude=${ORT.lon}&current=precipitation`;
  const res = await fetch(url, { signal: AbortSignal.timeout(20000) });
  if (!res.ok) throw new Error(`Wetterdienst antwortet mit HTTP ${res.status}`);
  const mm = (await res.json()).current?.precipitation;
  if (typeof mm !== 'number') throw new Error('Wetterdienst liefert keinen Niederschlagswert');
  return mm;
}

async function sende(server, topic, title, message) {
  const res = await fetch(server, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ topic, title, message, tags: ['umbrella'], priority: 4 }),
    signal: AbortSignal.timeout(20000),
  });
  if (!res.ok) throw new Error(`ntfy antwortet mit HTTP ${res.status}`);
}

function ladeZustand(datei) {
  try {
    return JSON.parse(fs.readFileSync(datei, 'utf8')) || {};
  } catch {
    return {}; // erster Lauf oder beschädigte Datei
  }
}

async function main(env, now = Date.now()) {
  const topic = (env.NTFY_TOPIC || '').trim();
  const server = env.NTFY_SERVER || 'https://ntfy.sh';
  const api = env.WETTER_API || 'https://api.open-meteo.com/v1/forecast';
  const datei = env.STATE_FILE || 'regen-state.json';
  const test = env.TEST_NACHRICHT === 'true';

  if (!topic) {
    if (test) throw new Error('Das Secret NTFY_TOPIC fehlt');
    console.log('::warning::Das Secret NTFY_TOPIC fehlt, es wird nichts geprüft.');
    return;
  }

  const mm = await holeNiederschlag(api);
  console.log(`${ORT.name}: ${mm} mm in den letzten 15 Minuten`);

  if (test) {
    await sende(server, topic, 'Regen-Alarm: Test', `Es funktioniert! Aktuell in ${ORT.name}: ${mm} mm Niederschlag.`);
    console.log('Testnachricht gesendet');
    return;
  }

  const alt = ladeZustand(datei);
  const { melden, state } = entscheide(mm, alt, now);
  if (melden) {
    // Erst senden, dann speichern: Schlägt das Senden fehl, versucht es der nächste Lauf erneut.
    await sende(server, topic, `Regen in ${ORT.name}`, `Es regnet gerade (${mm} mm in den letzten 15 Minuten).`);
    console.log('Nachricht gesendet');
  }
  if (state !== alt) fs.writeFileSync(datei, JSON.stringify(state));
}

module.exports = { entscheide, main, PAUSE_MS };

if (require.main === module) {
  main(process.env).catch((e) => {
    console.error(`::error::${e.message}`);
    process.exitCode = 1;
  });
}
