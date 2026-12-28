# ☔ Regen-Alarm Coma-ruga

Schickt eine Push-Nachricht aufs Handy, sobald es in Coma-ruga (43880, Tarragona) zu regnen beginnt. GitHub Actions fragt etwa alle 15 Minuten [Open-Meteo](https://open-meteo.com) ab und bei einem Ausfall [OpenWeatherMap](https://openweathermap.org). Die Nachricht kommt über die kostenlose App [ntfy](https://ntfy.sh). Ein eigener Server ist nicht nötig.

## Einrichten

1. Die App **ntfy** installieren (iPhone: App Store, Android: Play Store) und Mitteilungen erlauben.
2. In der App ein Thema mit einem langen, nicht erratbaren Namen abonnieren, z. B. `regen-` plus 16 zufällige Zeichen. Wer den Namen kennt, kann mitlesen und selbst Nachrichten senden, deshalb gehört er **nicht** in dieses öffentliche Repo.
3. Auf GitHub unter *Settings → Secrets and variables → Actions → New repository secret* ein Secret mit dem Namen `NTFY_TOPIC` und dem Themennamen als Wert anlegen.
4. Für die Ersatzquelle auf openweathermap.org ein kostenloses Konto anlegen und den API-Schlüssel als zweites Secret `OPENWEATHER_API_KEY` speichern. Ein neuer Schlüssel wird oft erst nach einigen Stunden aktiv, bis dahin meldet der Test `HTTP 401`. Ohne dieses Secret läuft der Alarm nur mit Open-Meteo.
5. Der Workflow muss auf `main` liegen, nur dort führt GitHub Zeitpläne aus.
6. Testen: *Actions → Regen-Alarm Coma-ruga → Run workflow*. Es kommt sofort eine Testnachricht, auch wenn es trocken ist. Sie zeigt, ob beide Wetterdienste antworten.

## Verhalten

- Gemeldet wird der **Regenbeginn** ab 0,1 mm in 15 Minuten (bei OpenWeatherMap entsprechend 0,4 mm pro Stunde). Eine neue Meldung gibt es erst, wenn es mindestens 2 Stunden trocken war. Beides lässt sich oben in `regen-alarm.js` ändern (`MIN_MM`, `PAUSE_MS`).
- Es wird auch nachts gemeldet. Ruhezeiten stellst du am Handy ein.

## Grenzen

- Die Werte stammen aus einem Wettermodell, nicht von einem Sensor vor Ort. Kurze, örtliche Schauer können fehlen oder falsch gemeldet werden.
- GitHub startet Zeitpläne oft verspätet und lässt einzelne Läufe manchmal aus.
- In öffentlichen Repos schaltet GitHub Zeitpläne nach 60 Tagen ohne Aktivität im Repo ab. Dann unter *Actions* wieder einschalten.
- Open-Meteo und ntfy begrenzen kostenlose Abfragen pro IP-Adresse, und GitHub-Rechner teilen sich ihre Adressen mit anderen Nutzern. Fällt Open-Meteo deshalb aus, springt OpenWeatherMap ein. Ist auch das nicht erreichbar oder lehnt ntfy ab, schlägt der Lauf fehl. Der nächste Lauf versucht es erneut, die Meldung kommt dann später.
