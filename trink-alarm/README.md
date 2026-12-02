# 💧 Trink-Alarm (Android)

Täglich um **8, 10, 12, 14, 16, 18 und 20 Uhr** (Ortszeit des Handys) klingelt
das Handy, vibriert und der Bildschirm leuchtet blinkend auf mit:

> **¡Carmen, es hora de beber!**

Der Alarm läuft auch bei gesperrtem Bildschirm, nach einem Neustart und nach
Zeitzonenwechsel weiter. Mit „¡Hecho! 💧“ wird er bestätigt.

## Installieren

1. Auf dem Android-Handy öffnen:
   <https://github.com/sigi75403-collab/Pok/releases/download/trink-alarm/TrinkAlarm.apk>
2. Die heruntergeladene Datei antippen. Beim ersten Mal fragt Android, ob der
   Browser „Apps aus unbekannten Quellen installieren“ darf → erlauben.
3. App **Trink-Alarm** öffnen und **Benachrichtigungen erlauben**.
4. Falls rote Hinweise erscheinen (Vollbild, exakte Alarme): auf den Knopf
   darunter tippen und die Erlaubnis einschalten.
5. „Test-Alarm in 10 Sekunden“ antippen und den Bildschirm sperren, um es
   auszuprobieren.

Tipp: Bei manchen Herstellern (Samsung, Xiaomi, Huawei …) in den
Akku-Einstellungen für Trink-Alarm „Nicht optimieren / Keine Einschränkung“
wählen, damit das System die App nicht schlafen legt.

## Bauen

Die APK baut GitHub Actions (`.github/workflows/trink-alarm.yml`) bei jedem
Push automatisch und stellt sie als Release `trink-alarm` bereit. Lokal:
`cd trink-alarm && gradle assembleDebug` (Android SDK nötig).
