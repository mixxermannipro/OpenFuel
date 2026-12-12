# Contributing to OpenFuel

Danke, dass du OpenFuel besser machen willst. Jeder Beitrag zählt: Code, Übersetzungen, Produktdaten, Design oder Fehlerberichte.

## Grundregeln

- Sei freundlich und respektvoll. Es gilt unser [Code of Conduct](CODE_OF_CONDUCT.md).
- Keine Paywalls, keine Werbung, kein Tracking, keine Zwangs-Accounts. Das ist das Versprechen der App.
- Keine API-Keys, Passwörter oder persönlichen Daten in Code, Commits oder Issues.
- Sicherheitslücken nicht öffentlich melden, sondern über [SECURITY.md](SECURITY.md).

## Fehler melden

Nutze die Issue-Vorlage **Bug Report**. Hilfreich sind: Android-Version, Gerät, Schritte zur Reproduktion, erwartetes und tatsächliches Verhalten, Screenshots wenn möglich.

## Feature vorschlagen

Nutze die Issue-Vorlage **Feature Request**. Beschreibe das Problem aus Nutzersicht, nicht nur die Lösung. OpenFuel bleibt bewusst schlank: Neue Funktionen müssen den Alltag wirklich schneller oder ehrlicher machen.

## Code beitragen

1. Repository forken und einen Branch erstellen, zum Beispiel `feature/health-connect-sync` oder `fix/barcode-absturz`.
2. Änderungen machen und lokal testen: `./gradlew assembleDebug` muss laufen.
3. Commit-Nachrichten klar und kurz, zum Beispiel `fix: Barcode-Scanner stürzt bei schlechtem Licht ab`.
4. Pull Request öffnen und die Vorlage ausfüllen: Was ändert sich, warum, wie wurde es getestet.

Kleine, fokussierte Pull Requests werden schneller geprüft als große. Bei größeren Änderungen bitte vorher ein Issue öffnen und die Richtung abstimmen.

## Übersetzungen

Alle Texte liegen in Sprachdateien, keine hartcodierten Strings im Code. Neue Sprache oder Korrektur: einfach die passende `strings.xml` ergänzen oder anpassen und per Pull Request einreichen.

## Produktdatenbank

Neue Produkte nur mit echten Etikett-Werten und korrektem Barcode. Keine geschätzten oder erfundenen Nährwerte. Quelle angeben, zum Beispiel Markt und Produktname.

## Design

OpenFuel nutzt dezentes Liquid Glass: matte, fast deckende Karten mit feiner Lichtkante, ruhige dunkle Flächen, kein Glow, keine Farbverläufe, keine Emoji-Symbole. Animationen sind federnde Springs, aber nie auf Kosten der Geschwindigkeit. Eintragen muss in unter 10 Sekunden gehen.

## Lizenz

Mit deinem Beitrag stimmst du zu, dass er unter der [MIT-Lizenz](LICENSE) des Projekts veröffentlicht wird.
