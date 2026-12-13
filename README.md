<div align="center">

# OpenFuel

**Der kostenlose, quelloffene KI-Kalorientracker für Android.**
Kein Abo. Kein Account. Keine Werbung. Deine Daten bleiben auf deinem Gerät.

[![License: MIT](https://img.shields.io/badge/License-MIT-emerald.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(minSdk%2024)-brightgreen.svg)](#installation)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF.svg)](#technik)
[![Privacy](https://img.shields.io/badge/Privacy-Local%20First-blue.svg)](PRIVACY.md)

[**Landingpage**](https://mixxermannipro.github.io/OpenFuel/) · [Screenshots](#screenshots) · [Funktionen](#funktionen) · [Installation](#installation) · [Datenschutz](#datenschutz) · [Mitmachen](CONTRIBUTING.md)

</div>

---

## Screenshots

OpenFuel bietet zwei eigenständige, jederzeit in den Einstellungen umschaltbare Design-Systeme — **Liquid Glass** und **Material 3 Expressive** — jeweils mit Dark Mode, Light Mode und frei wählbaren Akzentfarben.

<div align="center">

| Liquid Glass | Material 3 Expressive |
| :---: | :---: |
| <img src="docs/screenshots/today-liquid-glass.png" alt="OpenFuel Heute-Ansicht im Liquid-Glass-Design (Dark Mode)" width="280" /> | <img src="docs/screenshots/today-material3-expressive.png" alt="OpenFuel Heute-Ansicht im Material-3-Expressive-Design (Dark Mode)" width="280" /> |
| *Heute (Dark Mode) – Liquid Glass* | *Heute (Dark Mode) – Material 3 Expressive* |
| <img src="docs/screenshots/history-liquid-glass.png" alt="OpenFuel Verlauf-Ansicht im Liquid-Glass-Design (Light Mode)" width="280" /> | <img src="docs/screenshots/history-material3-expressive.png" alt="OpenFuel Verlauf-Ansicht im Material-3-Expressive-Design (Light Mode)" width="280" /> |
| *Verlauf & Statistik (Light Mode) – Liquid Glass* | *Verlauf & Statistik (Light Mode) – Material 3 Expressive* |

</div>

## Warum OpenFuel?

Die großen Kalorientracker haben ein Geschäftsmodell: Grundfunktionen wie der Barcode-Scanner, Makros in Gramm oder der Datenexport stecken hinter einem Abo, dazu Werbung, Zwangs-Accounts und Datenbanken voller falscher Einträge.

OpenFuel macht das Gegenteil:

- **Alles Grundlegende ist gratis. Für immer.** Barcode-Scanner, Makros in Gramm, Mikronährstoffe, Rezepte, Export, Health Connect und KI-Schätzung ohne Paywall, ohne Testphase, ohne Kreditkarte.
- **Deine eigenen API-Keys (12 Anbieter).** Die optionale KI-Schätzung läuft über deinen eigenen Key – wählbar aus **Google AI Studio (Gemini), OpenRouter, OpenAI, Anthropic (Claude), Groq, Mistral AI, Together AI, Fireworks AI, DeepSeek, xAI (Grok), Cerebras** oder einer **eigenen OpenAI-kompatiblen API** (z. B. Ollama / LiteLLM / Self-Hosted). Kein Mittelsmann, kein Abo.
- **Local First.** Kein Account, keine Cloud, kein Tracking, keine Analytics. Alle Daten liegen nur auf deinem Handy.
- **Für den deutschen Markt gebaut.** Eigene geprüfte Produktdatenbank mit echten Produkten aus Edeka, Netto, Norma, Lidl, Aldi Süd und vom Bäcker, dazu Open Food Facts. Die KI kennt bayerische Standardportionen: Breze 85 g, Weißwurst 60 g, Leberkäs-Semmel 180 g.
- **Ehrlich statt magisch.** Jede Zahl zeigt ihre Quelle: Etikett, eigene Datenbank, Open Food Facts oder KI-Schätzung. Korrekturen werden gespeichert und wiederverwendet.

## Funktionen

### Eintragen in unter 10 Sekunden
- Direkteinstieg auf **„Heute“** ohne Pflicht-Onboarding, ohne Account, ohne Key und ohne vorausgefülltes Ziel
- Plus-Schnellmenü zeigt **Zuletzt & Favoriten** ganz oben (1-Tipp ohne KI), daneben Suche, Barcode, Foto, Text/Sprache und Manuell
- Einheitlicher Prüfschritt mit klarer Basis (**Pro 100 g/ml** vs. **Für meine Portion**), Dezimalkomma, getrennten Einheiten (`g`/`ml`/`Stück`) und ehrlichen fehlenden Werten (`–` statt `0`)
- Eigene Rezepte mit Pro-Portion-Vorschau und persönliche Barcode-Produkte über Etikett-Scan oder manuelle Anlage

### KI-Schätzung mit eigenem Key (BYOK)
- **12 Anbieter integriert:** Google Gemini, OpenRouter (inkl. `:free`- & Vision-Modelle), OpenAI, Anthropic Claude, Groq, Mistral AI, Together AI, Fireworks AI, DeepSeek, xAI Grok, Cerebras sowie **Custom OpenAI-kompatibel** (Ollama, LM Studio, LiteLLM)
- Geführte Einrichtung, Key-Test-Button, transparente Daten-Hinweise vor jeder Anfrage und klare Fehlermeldungen mit erhaltenem Entwurf
- Ergebnis immer prüfbar: Zutaten einzeln, Portionen editierbar, verstecktes Öl und Saucen als Annahme markiert
- Kalorien, Makros, Ballaststoffe, Zucker, Salz und 20 Mikronährstoffe
- „Was kann ich noch essen?" schlägt optional vor, was zu deinen übrigen Makros passt

### Optionale Ziele ohne Schuldgefühle
- Kalorienziel komplett optional (standardmäßig aus) – jederzeit nach Mifflin-St Jeor aktivierbar oder ausblendbar
- Adaptives Tagesziel als explizites Opt-in: lernt deinen echten Verbrauch aus Gewichtstrend und Zufuhr
- Defizit/Aufbau per Regler von -1.000 bis +800 kcal, hart gedeckelt auf 3.500 kcal pro Tag
- Transparenter 7-/30-Tage-Durchschnitt (fehlende Tage zählen nicht als 0), keine roten Warnzahlen, keine Schuld-Texte

### Verlauf und Gesundheit
- 7/30-Tage-Verlauf, Gewichts-Log mit Trendkurve
- Health Connect optional: Aktivkalorien, Schritte, Gewicht und Ernährung synchronisieren
- Manuell eingetragene Aktivkalorien haben immer Vorrang
- Widgets für übrige Kalorien, Protein-Fortschritt und Schnell-Eintrag

### Design
- Zwei umschaltbare Design-Systeme: **Liquid Glass** und **Material 3 Expressive** mit wählbaren Akzentfarben
- Butterweiche Spring-Animationen, haptisches Feedback, Wisch-Navigation im Dock und bis zu 120 Hz
- Dark Mode, Light Mode und Systemmodus
- Mehrsprachig: Deutsch, Englisch, Spanisch, Französisch, Italienisch, Türkisch
- Metrische und imperiale Einheiten, große Schrift und TalkBack unterstützt

## Installation

OpenFuel befindet sich in aktiver Entwicklung. Bitte unterscheide klar zwischen **CI-Testdownloads** und einem **späteren öffentlichen Release**:

- **Öffentliches Release (signiert):** Version **0.0.1** ist unter [GitHub Releases](https://github.com/mixxermannipro/OpenFuel/releases/tag/v0.0.1) verfügbar (mit geprüfter Signatur, Versionsdaten und Play-Store-AAB `OpenFuel-v0.0.1.aab`).
- **CI-Testdownload (Debug-APK für Entwickler & Tester):** Unter *Actions → Android CI* entsteht bei Code-Änderungen ein zeitlich begrenztes Debug-Artefakt (`openfuel-debug-apk`) mit Wegwerf-Debug-Signatur. Es dient ausschließlich zum Testen und ist nicht update-kompatibel mit einem späteren signierten Release.

### Selbst bauen

```bash
git clone https://github.com/mixxermannipro/OpenFuel.git
cd OpenFuel
./gradlew assembleDebug
```

Die Debug-APK liegt danach unter `app/build/outputs/apk/debug/`. Alternativ das Projekt in Android Studio öffnen und auf einem Gerät oder Emulator starten.

**Voraussetzungen & Android-Mindestversion:**
- Gradle konfiguriert **`minSdk 24` (Android 7.0)**. Die API-24-Kompatibilität (inkl. sicherer Abschaltung von Health Connect auf Android 7.0/7.1) wird per Robolectric-Tests auf SDK 24 und im Emulator-Smoke-Workflow (API 24 & API 35) geprüft.
- Optionale **Health-Connect-Synchronisation** erfordert Android 8.0 (API 26) oder neuer; auf Android 7.x bleiben alle Kernfunktionen (manuelles Eintragen, Suche, Barcode, Verlauf, Backup) uneingeschränkt nutzbar.
- Zum Bauen: Android Studio und JDK 17.

## KI-Key einrichten (optional)

Ohne Key funktionieren Barcode, Suche, manuelles Eintragen, Rezepte und Verlauf vollständig. Für die KI-Schätzung kannst du einen eigenen Key (oder einen lokalen Server wie Ollama) nutzen:

1. In der App: Profil → KI-Schätzung → Anbieter wählen (z. B. Google AI Studio, OpenRouter, OpenAI, Claude, Groq, Mistral, Together, Fireworks, DeepSeek, xAI, Cerebras oder Custom)
2. Über den Direktlink einen Key erstellen (z. B. [Google AI Studio](https://aistudio.google.com/apikey), [OpenRouter](https://openrouter.ai/keys) oder [Groq](https://console.groq.com/keys)) – oder bei **Custom** direkt deine lokale Endpunkt-URL eintragen
3. Key einfügen, Verbindung testen, fertig

Der Key wird AES-256-verschlüsselt im Android Keystore gespeichert, niemals im Backup exportiert und nie wieder im Klartext angezeigt (nur die letzten 4 Zeichen).

## Datenschutz

Kurz gesagt: Es gibt keine Server, auf denen deine Daten liegen könnten.

- Kein Account, keine Cloud, keine Werbung, kein Tracking, keine Analytics
- Alle Daten nur lokal auf dem Gerät, komplett offline nutzbar
- Nur KI-Schätzung und Open-Food-Facts-Abfrage brauchen Netz, ehrlich angezeigt
- Export und Import aller Daten als JSON und CSV, kostenlos, kein Lock-in

Details in [PRIVACY.md](PRIVACY.md).

## Technik

- Kotlin und Jetpack Compose, Material 3 Expressive mit Liquid-Glass-Design
- Room für lokale Daten, Android Keystore für den API-Key-Tresor
- Health Connect für optionale Synchronisation
- Open Food Facts als Ergänzung zur eigenen Produktdatenbank

## Mitmachen

Beiträge sind willkommen: Code, Übersetzungen, Produktdaten oder Fehlerberichte. Bitte lies vorher [CONTRIBUTING.md](CONTRIBUTING.md) und unseren [Code of Conduct](CODE_OF_CONDUCT.md).

Sicherheitslücken bitte nicht öffentlich melden, sondern wie in [SECURITY.md](SECURITY.md) beschrieben.

## Lizenz

OpenFuel steht unter der [MIT-Lizenz](LICENSE). Jeder darf die App nutzen, ändern und weitergeben.

---

<div align="center">

**OpenFuel** – Ernährung tracken. Flüssig. Privat. 100% Open Source.

</div>
