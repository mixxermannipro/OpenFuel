# Datenschutzerklärung

OpenFuel ist so gebaut, dass es möglichst wenig über dich weiß. Diese Erklärung beschreibt ehrlich, was die App tut und was nicht.

## Kurz gesagt

- Kein Account, keine Registrierung, keine Cloud
- Keine Werbung, kein Tracking, keine Analytics
- Alle deine Daten bleiben lokal auf deinem Gerät
- Die App funktioniert komplett offline

## Welche Daten die App speichert

Nur lokal auf deinem Handy, in der App-Datenbank:

- Profil: Alter, Größe, Gewicht, Geschlecht, Aktivität und Ziel
- Eingetragene Mahlzeiten, Rezepte, Favoriten und Gewicht
- Einstellungen wie Sprache, Design und Einheiten
- Deine API-Keys, AES-256-verschlüsselt im Android Keystore

Diese Daten verlassen dein Gerät nicht, außer du exportierst sie selbst als JSON- oder CSV-Datei.

## Wann die App Netz braucht

Nur in zwei Fällen, und nur wenn du es auslöst:

1. **KI-Schätzung:** Foto, Text oder Spracheingabe gehen direkt an den von dir gewählten Anbieter (Google AI Studio oder Groq), mit deinem eigenen API-Key. OpenFuel hat keinen Server dazwischen und sieht die Daten nicht. Es gelten die Datenschutzbestimmungen des jeweiligen Anbieters.
2. **Open Food Facts:** Bei Barcode-Scan oder Suche fragt die App die offene Produktdatenbank Open Food Facts ab, wenn das Produkt nicht in der eigenen Offline-Datenbank ist.

Ohne diese beiden Funktionen braucht die App keine Internetverbindung.

## Health Connect

Health Connect ist optional und standardmäßig aus. Nur mit deiner ausdrücklichen Berechtigung liest die App Aktivkalorien, Schritte, Gewicht und Körperfett und schreibt Ernährung und Gewicht zurück. Du kannst die Berechtigung jederzeit in den Android-Einstellungen widerrufen. Manuell eingetragene Aktivkalorien haben immer Vorrang.

## Berechtigungen

- **Kamera:** nur für Barcode-Scanner und Essensfoto, nur wenn du sie öffnest
- **Mikrofon:** nur für die Spracheingabe, nur wenn du sie startest
- **Health Connect:** nur nach deiner ausdrücklichen Zustimmung
- **Benachrichtigungen:** nur für optionale sanfte Erinnerungen, abschaltbar

## Deine Rechte

Weil alle Daten nur auf deinem Gerät liegen, hast du die volle Kontrolle: Export jederzeit als JSON oder CSV, Löschen durch Deinstallation oder Löschen der App-Daten. Es gibt keine Kopie auf einem Server, die jemand löschen müsste.

## Änderungen

Ändert sich an dieser Erklärung etwas, wird es hier und im [CHANGELOG](CHANGELOG.md) dokumentiert.
