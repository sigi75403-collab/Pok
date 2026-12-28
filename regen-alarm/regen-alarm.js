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

async function holeJson(dienst, url) {
  const res = await fetch(url, { signal: AbortSignal.timeout(20000) });
  if (!res.ok) throw new Error(`${dienst} antwortet mit HTTP ${res.status}`);
  return res.json();
}

// Beide Quellen liefern { mm, text }: mm ist auf 15 Minuten bezogen, text steht in der Nachricht.
async function openMeteo(api) {
  const d = await holeJson('Open-Meteo', `${api}?latitude=${ORT.lat}&longitude=${ORT.lon}&current=precipitation`);
  const mm = d.current?.precipitation;
  if (typeof mm !== 'number') throw new Error('Open-Meteo liefert keinen Niederschlagswert');
  return { mm, text: `${mm} mm in den letzten 15 Minuten, Open-Meteo` };
}

async function openWeather(api, key) {
  const d = await holeJson('OpenWeatherMap', `${api}?lat=${ORT.lat}&lon=${ORT.lon}&appid=${encodeURIComponent(key)}`);
  if (!Array.isArray(d.weather)) throw new Error('OpenWeatherMap liefert keine Wetterdaten');
  // Bei trockenem Wetter fehlen rain und snow in der Antwort. Die Werte gelten pro Stunde.
  const proStunde = (d.rain?.['1h'] ?? 0) + (d.snow?.['1h'] ?? 0);
  return { mm: proStunde / 4, text: `${proStunde} mm pro Stunde, OpenWeatherMap` };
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
  const key = (env.OPENWEATHER_API_KEY || '').trim();
  const meteo = () => openMeteo(env.WETTER_API || 'https://api.open-meteo.com/v1/forecast');
  const ersatz = () => openWeather(env.OPENWEATHER_API || 'https://api.openweathermap.org/data/2.5/weather', key);
  const datei = env.STATE_FILE || 'regen-state.json';
  const test = env.TEST_NACHRICHT === 'true';

  if (!topic) {
    if (test) throw new Error('Das Secret NTFY_TOPIC fehlt');
    console.log('::warning::Das Secret NTFY_TOPIC fehlt, es wird nichts geprüft.');
    return;
  }

  if (test) {
    // Beide Quellen prüfen, damit ein falscher Schlüssel nicht erst im Ernstfall auffällt.
    const status = (abfrage) => abfrage().then((w) => w.text, (e) => `Fehler: ${e.message}`);
    const zeilen = [await status(meteo), key ? await status(ersatz) : 'OpenWeatherMap: kein Schlüssel hinterlegt'];
    await sende(server, topic, 'Regen-Alarm: Test', `Nachrichten kommen an. Wetterdaten:\n${zeilen.join('\n')}`);
    console.log(`Testnachricht gesendet\n${zeilen.join('\n')}`);
    return;
  }

  const { mm, text } = await meteo().catch((e) => {
    if (!key) throw e;
    console.log(`::warning::${e.message}, nutze OpenWeatherMap`);
    return ersatz();
  });
  console.log(`${ORT.name}: ${text}`);

  const alt = ladeZustand(datei);
  const { melden, state } = entscheide(mm, alt, now);
  if (melden) {
    // Erst senden, dann speichern: Schlägt das Senden fehl, versucht es der nächste Lauf erneut.
    await sende(server, topic, `Regen in ${ORT.name}`, `Es regnet gerade (${text}).`);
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
