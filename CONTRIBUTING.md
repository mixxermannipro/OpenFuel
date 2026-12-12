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

## Arbeitsablauf: Branch, PR, Merge

**`main` ist die Single Source of Truth und geschützt.** Niemand pusht direkt auf `main`, auch nicht der Maintainer und keine KI-Agenten. Jede Änderung läuft über einen eigenen Branch und einen Pull Request.

1. Eigenen Branch von `main` erstellen: `feature/...`, `fix/...`, `docs/...` oder `ci/...`, zum Beispiel `feature/health-connect-sync`.
2. Änderungen auf dem Branch machen und lokal testen: `./gradlew assembleDebug` muss laufen.
3. Commit-Nachrichten klar und kurz, zum Beispiel `fix: Barcode-Scanner stürzt bei schlechtem Licht ab`.
4. Pull Request gegen `main` öffnen und die Vorlage ausfüllen: Was ändert sich, warum, wie wurde es getestet.
5. **Diff prüfen:** Der komplette Diff wird im PR gelesen, bevor gemergt wird. Keine fremden oder versehentlichen Änderungen, keine Geheimnisse.
6. **Checks müssen grün sein:** Android CI (Build, Tests, Lint), CodeQL, Gitleaks und Dependency Review laufen automatisch und müssen bestehen. Branch vorher auf den neuesten Stand von `main` bringen.
7. Erst dann mergen, bevorzugt als Squash Merge, und den Branch danach löschen.

Kleine, fokussierte Pull Requests werden schneller geprüft als große. Bei größeren Änderungen bitte vorher ein Issue öffnen und die Richtung abstimmen.

## Code beitragen

Externe Beiträge laufen genauso: Repository forken, Branch erstellen, Pull Request gegen `main` öffnen. Der Ablauf oben gilt für alle.

## Übersetzungen

Alle Texte liegen in Sprachdateien, keine hartcodierten Strings im Code. Neue Sprache oder Korrektur: einfach die passende `strings.xml` ergänzen oder anpassen und per Pull Request einreichen.

## Produktdatenbank

Neue Produkte nur mit echten Etikett-Werten und korrektem Barcode. Keine geschätzten oder erfundenen Nährwerte. Quelle angeben, zum Beispiel Markt und Produktname.

## Design

OpenFuel nutzt dezentes Liquid Glass: matte, fast deckende Karten mit feiner Lichtkante, ruhige dunkle Flächen, kein Glow, keine Farbverläufe, keine Emoji-Symbole. Animationen sind federnde Springs, aber nie auf Kosten der Geschwindigkeit. Eintragen muss in unter 10 Sekunden gehen.

## Lizenz

Mit deinem Beitrag stimmst du zu, dass er unter der [MIT-Lizenz](LICENSE) des Projekts veröffentlicht wird.
