<div align="center">

# OpenFuel

**Der kostenlose, quelloffene KI-Kalorientracker für Android.**
Kein Abo. Kein Account. Keine Werbung. Deine Daten bleiben auf deinem Gerät.

[![License: MIT](https://img.shields.io/badge/License-MIT-emerald.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-brightgreen.svg)](#installation)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF.svg)](#technik)
[![Privacy](https://img.shields.io/badge/Privacy-Local%20First-blue.svg)](PRIVACY.md)

[**Landingpage**](https://mixxermannipro.github.io/OpenFuel/) · [Funktionen](#funktionen) · [Installation](#installation) · [Datenschutz](#datenschutz) · [Mitmachen](CONTRIBUTING.md)

</div>

---

## Warum OpenFuel?

Die großen Kalorientracker haben ein Geschäftsmodell: Grundfunktionen wie der Barcode-Scanner, Makros in Gramm oder der Datenexport stecken hinter einem Abo, dazu Werbung, Zwangs-Accounts und Datenbanken voller falscher Einträge.

OpenFuel macht das Gegenteil:

- **Alles Grundlegende ist gratis. Für immer.** Barcode-Scanner, Makros in Gramm, Mikronährstoffe, Rezepte, Export, Health Connect und KI-Schätzung ohne Paywall, ohne Testphase, ohne Kreditkarte.
- **Deine eigenen API-Keys.** Die KI-Schätzung läuft über deinen kostenlosen Google-AI-Studio- oder Groq-Key. Kein Mittelsmann, keine Kosten, kein Abo.
- **Local First.** Kein Account, keine Cloud, kein Tracking, keine Analytics. Alle Daten liegen nur auf deinem Handy.
- **Für den deutschen Markt gebaut.** Eigene geprüfte Produktdatenbank mit echten Produkten aus Edeka, Netto, Norma, Lidl, Aldi Süd und vom Bäcker, dazu Open Food Facts. Die KI kennt bayerische Standardportionen: Breze 85 g, Weißwurst 60 g, Leberkäs-Semmel 180 g.
- **Ehrlich statt magisch.** Jede Zahl zeigt ihre Quelle: Etikett, eigene Datenbank, Open Food Facts oder KI-Schätzung. Korrekturen werden gespeichert und wiederverwendet.

## Funktionen

### Eintragen in unter 10 Sekunden
- Foto, Text, Sprache, Barcode/Suche oder manuell, über den Plus-Button im Dock
- Favoriten und Zuletzt ganz oben, Gestern kopieren je Mahlzeit oder ganzer Tag
- Eigene Rezepte und Mahlzeit-Vorlagen mit einem Tipp eintragen
- Nährwert-Etikett fotografieren, die KI liest die Werte direkt ab

### KI-Schätzung mit eigenem Key (BYOK)
- Anbieter wählbar: Google AI Studio (Gemini) oder Groq, nur Free-Tier-Modelle
- Geführte Einrichtung in unter einer Minute, Key-Test-Button, klare Fehlermeldungen
- Ergebnis immer prüfbar: Zutaten einzeln, Portionen editierbar, verstecktes Öl und Saucen als Annahme markiert
- Kalorien, Makros, Ballaststoffe, Zucker, Salz und 20 Mikronährstoffe
- „Was kann ich noch essen?" schlägt vor, was zu deinen übrigen Makros passt

### Ziele ohne Schuldgefühle
- Bedarf nach Mifflin-St Jeor, Onboarding in unter einer Minute
- Adaptives Tagesziel: Die App lernt deinen echten Verbrauch aus Gewichtstrend und Zufuhr
- Defizit/Aufbau per Regler von -1.000 bis +800 kcal, hart gedeckelt auf 3.500 kcal pro Tag
- Wochen-Rückblick statt Tagesverurteilung, Serie mit Ruhetagen, keine roten Warnzahlen

### Verlauf und Gesundheit
- 7/30-Tage-Verlauf, Gewichts-Log mit Trendkurve
- Health Connect optional: Aktivkalorien, Schritte, Gewicht und Ernährung synchronisieren
- Manuell eingetragene Aktivkalorien haben immer Vorrang
- Widgets für übrige Kalorien, Protein-Fortschritt und Schnell-Eintrag

### Design
- Dezentes Liquid Glass, butterweiche Spring-Animationen, Wisch-Navigation im Dock
- Dark Mode, Light Mode und Systemmodus
- Mehrsprachig: Deutsch, Englisch, Spanisch, Französisch, Italienisch, Türkisch
- Metrische und imperiale Einheiten, große Schrift und TalkBack unterstützt

## Installation

OpenFuel ist aktuell in Entwicklung. So baust du die App selbst:

```bash
git clone https://github.com/mixxermannipro/OpenFuel.git
cd OpenFuel
./gradlew assembleDebug
```

Die APK liegt danach unter `app/build/outputs/apk/debug/`. Alternativ das Projekt in Android Studio öffnen und auf einem Gerät oder Emulator starten.

**Voraussetzungen:** Android Studio, JDK 17, Android 8.0 (API 26) oder neuer.

## KI-Key einrichten (optional)

Ohne Key funktionieren Barcode, Suche, manuelles Eintragen, Rezepte und Verlauf vollständig. Für die KI-Schätzung brauchst du einen kostenlosen Key:

1. In der App: Profil → KI-Schätzung → Anbieter wählen
2. Über den Direktlink einen kostenlosen Key erstellen ([Google AI Studio](https://aistudio.google.com/apikey) oder [Groq](https://console.groq.com/keys))
3. Key einfügen, testen, fertig

Der Key wird AES-256-verschlüsselt im Android Keystore gespeichert und nie wieder angezeigt, nur die letzten 4 Zeichen.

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
