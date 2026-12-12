# KlarKal

Ein kostenloser, quelloffener, nativer Android-Kalorientracker auf Deutsch (Kotlin, Jetpack Compose, Material 3) im **Liquid-Glass-Design** (Dark Mode, mobile first).

**Kein Account, keine Cloud, keine Werbung, kein Tracking.** Alle Ernährungs-, Gewichts- und Profildaten bleiben ausschließlich lokal auf dem Gerät in einer Room-Datenbank.

## Funktionen

- **Liquid-Glass-Design & Federphysik:** Ruhige dunkle Flächen mit feiner Lichtkante oben, gestaffeltem Einblenden, sanftem Press-Feedback, animierten Zahlen und per Wischgeste schließbaren Sheets.
- **Schwebende Liquid-Glass-Navigationspille:** Tabs *Heute*, *Verlauf* und *Profil*. Finger gedrückt halten und nach links/rechts wischen bewegt die Glas-Linse 1:1 mit geschwindigkeitsabhängiger Dehnung, wachsenden Icons, Live-Tab-Wechsel, Haptik und Abbruch-Wiederherstellung. Blendet beim Runterscrollen aus und beim Hochscrollen wieder ein.
- **Heute-Ansicht:** Großer Kalorien-Ring mit übrigen Kalorien, Makro-Balken und farbigen Protein-/Kohlenhydrate-/Fett-Kacheln (Gramm & Prozent). Antippbare Aufschlüsselungs-Leiste (*Verbrauch | Defizit/Aufbau › | Aktiv › | Ziel*).
- **Mifflin-St Jeor & Zielstrategie:** Grundumsatz + Alltagsverbrauch ohne Sportuhr-Aktivkalorien, Defizit/Aufbau per Regler von `-1.000` bis `+800 kcal`, harte Obergrenze bei `3.500 kcal/Tag`, muskelerhaltende Makroverteilung (*Fett verlieren ohne Muskelverlust*). Kompakte Aktivkalorien-Eingabe über die Aktiv-Zelle.
- **Mahlzeiten & Mikronährstoffe:** Frühstück, Mittagessen, Abendessen und Snacks mit *„Gestern übernehmen“* sowie Tages-Summe für 20 Mikronährstoffe, Ballaststoffe, Zucker und Salz.
- **Essen eintragen:** Über den Plus-Button wählbar: **Foto** (Kamera oder Photo Picker + optionaler Text), **Schreiben** (KI-Freitext), **Barcode / Suche** (Kamera-Scanner mit CameraX + ML Kit oder EAN-Eingabe, Favoriten & Zuletzt) und **Manuell**.
- **Lokale deutsche Produktdatenbank:** Eingebaute JSON-Datenbank (`app/src/main/assets/german_products.json`) mit echten Produkten aus deutschen Supermärkten (Edeka, Lidl, Aldi Süd, Netto, Norma) sowie bayerischen Bäcker-Klassikern (Breze 85 g, Weißwurst 60 g, Leberkäs-Semmel 180 g u. v. m.). Suche, Barcode und KI gleichen bekannte Produkte zuerst exakt mit dieser Datenbank ab, ergänzt durch Open Food Facts (DE).
- **KI-Schätzung mit eigenen Free-Tier-Keys:** Wahlweise **Google AI Studio (Gemini Flash / Flash-Lite / Gemma)** oder **Groq (Chat-/Vision-Modelle)**. Lokaler, mit Android Keystore (AES-256-GCM) verschlüsselter API-Key-Tresor (zeigt nur die letzten 4 Zeichen). Live-Modelllisten aktualisieren sich automatisch spätestens nach 24 Stunden. Automatischer Wiederholungsversuch bei kurzzeitiger Überlastung oder Rate-Limit.
- **Verlauf & Profil:** 7-/30-Tage-Balkendiagramm, Serie (Streak), animierte Gewichtslinie mit Gewichts-Log sowie editierbares Profil.

## Datenschutz & Sicherheit

- Keine API-Keys oder persönlichen Daten im Quellcode oder Repository.
- Eigene API-Keys werden ausschließlich lokal per Android Keystore (AES-256-GCM) verschlüsselt gespeichert.
- KI-Anfragen werden niemals im Hintergrund ausgelöst, sondern ausschließlich nach aktivem Antippen durch den Nutzer.

## Build

```bash
./gradlew assembleDebug
```

## Lizenz

MIT-Lizenz – siehe [LICENSE](LICENSE).
