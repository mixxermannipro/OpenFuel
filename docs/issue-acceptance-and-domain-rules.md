# OpenFuel — Abnahmebericht & Dokumentation fachlicher Regeln

Dieser Bericht dokumentiert die vollständige Umsetzung und Abnahme der beiden GitHub-Issues:
1. **Deterministische Unit- & Robolectric-Tests im bestehenden CI-Workflow** inkl. Audit bestehender Rechenregeln und negativem Mutationsnachweis.
2. **Persönliche Barcode-Produkte aus Etikett-Scan oder manueller Eingabe** inkl. Basis-/Einheiten-Normalisierung, lokaler JSON-Sicherung und ehrlicher Netzwerk-/KI-Transparenz.

---

## 1. Abnahme-Checkliste

### Issue 1 — Deterministische Tests & bestehende Rechenlogik

| Kriterium | Status | Nachweis |
| --- | --- | --- |
| Tests laufen im bestehenden PR-Check (`.github/workflows/android-ci.yml`) ohne echte API- oder Netzwerkaufrufe | Bestanden | `./gradlew :app:testDebugUnitTest --stacktrace` (29 Tests, 0 Fehler, 0 übersprungen); `OpenFoodFactsClient` durch deterministische Test-Doubles ersetzt (`failOnAnyCall = true` im Offline-Pfad). |
| Einheiten & Portionen (`kcal`/`kJ`, `g`/`mg`, `kg`/`lb`, `g`/`oz`, `cm`/`ft′in″`, `100 g` / `100 ml` / `Portion`) | Bestanden | `UnitsPortionsAndLabelNormalizerTest` mit unabhängig per Hand berechneten Erwartungswerten (`1046 kJ = 250.0 kcal`, `250 ml` -> `100 ml`, `450 mg = 0.45 g`). |
| Zwischensummen (Mahlzeiten, Tagessummen, optionale `null`-Werte, Mikronährstoffe, KI-Summen) | Bestanden | `UnitsPortionsAndLabelNormalizerTest` + `NutritionTotalsAndReloggingTest` prüfen `NutritionTotals.computeSubtotal`, `computeMealSubtotals`, `scaleProductPortion` und `scaleRecipeServings`. |
| Erneutes Eintragen (Gestern-Mahlzeit, kompletter Tag, Löschen & Rückgängig, Rezept-Portionen inkl. Mikros, Korrektur-Speicher) | Bestanden | `NutritionTotalsAndReloggingTest` gegen In-Memory-Room-Datenbank (Robolectric SDK 35). |
| Barcode-Treffer / Fehlschlag & persönliche Produkte | Bestanden | `BarcodeAndPersonalProductTest` prüft Offline-Fehlschlag, lokalen Katalog-Treffer, Online-Fallback, persönliche Priorität, Überschreiben, Suche/Deduplizierung und JSON-v4-Backup-Roundtrip. |
| Bestehende Kalorienrechenlogik als Ist-Verhalten (keine medizinische Empfehlung) | Bestanden | `CalorieCalculatorTest` (10 Tests) prüft Mifflin-St Jeor, Grenzen (`-1000..+800`, `1250`/`1400`, `3500`), Makro-Ziele, adaptives TDEE (`computeAdaptiveInsight`), Wochenrückblick und Altersberechnung. |
| Negativer Mutationsnachweis: 1 kaputter Rechenfall & 1 kaputter Korrekturfall erzeugen Fehler | Bestanden | Siehe Abschnitt 3 (beide Mutationen lokal isoliert ausgeführt, rote Testfehler bestätigt, danach vollständig zurückgesetzt). |
| Fachlich fragwürdige Regeln dokumentiert statt stillschweigend geändert | Bestanden | Siehe Abschnitt 2 sowie Inline-Kommentare direkt in `CalorieCalculatorTest.kt` und `UnitsPortionsAndLabelNormalizerTest.kt`. |

### Issue 2 — Persönliche Barcode-Produkte & ehrliche Datenschutz-Kommunikation

| Kriterium | Status | Nachweis |
| --- | --- | --- |
| Gescannte / nicht gefundene Barcodes werden in den bestehenden Etikett-Dialog übernommen | Bestanden | `FoodSearchAndManualSheets` übergibt `lastBarcodeNotFound` an `MainViewModel.prepareLabelDialog(...)` -> `AiEstimationSheet` -> `PersonalProductLabelEditor`. |
| Nährwertbasis (`Pro 100 g`, `Pro 100 ml`, `Pro Portion`) und Einheiten (`kcal`/`kJ`, `g`/`mg` bei Salz) sichtbar & korrigierbar | Bestanden | `PersonalProductLabelEditor` + `LabelNutritionNormalizer`; automatische Umrechnung beim Einheitenwechsel, Live-Vorschau auf `100 g` bzw. `100 ml`. |
| Unlesbare / fehlende Werte bleiben strikt `null` (nie still als `0`) | Bestanden | `AiServiceClient.parseLabelDraftFromJson`, `LabelNutritionNormalizer.parseOptionalDecimal` und `PersonalProductEntity` mit nullable Feldern (`proteinPer100`..`saltPer100`). |
| Speicherung erst nach ausdrücklicher Bestätigung (Abbrechen speichert nichts) | Bestanden | Bestätigungs-Buttons (`Nur speichern`, `Speichern & zu …`) getrennt von `Abbrechen`; im Test `unconfirmed draft saves nothing` verifiziert. |
| Nach Bestätigung: Offline-Barcode-Treffer mit höchster Priorität & Überschreiben bei gleichem Barcode | Bestanden | `NutritionRepository.lookupBarcode`: 1. `personal_products` (offline) -> 2. lokaler Katalog -> 3. Open Food Facts (nur online). `savePersonalProduct` aktualisiert bestehenden Barcode-Eintrag konfliktfrei. |
| Suche, Deduplizierung & lokales JSON-Backup (Export/Import) | Bestanden | `NutritionRepository.searchProducts` priorisiert eigene Produkte und dedupliziert Barcodes; `BackupManager` Schema v4 exportiert/importiert `personalProducts` abwärtskompatibel zu v3. |
| Funktioniert manuell ohne KI-Key oder Internet | Bestanden | Bei fehlendem KI-Key oder Offline-Status öffnet der Etikett-Dialog direkt im manuellen Modus mit vorausgefülltem Barcode. |
| Kein automatisches Hochladen & ehrliche Hinweise zu Open Food Facts und KI-Foto-Scan | Bestanden | Persönliche Produkte werden ausschließlich lokal in Room (`personal_products`) gespeichert. Hinweise in Suche (`barcode_external_lookup_notice`), Etikett-Scan (`ai_label_provider_disclosure`) und Datenschutz (`privacy_body`) in allen 6 Sprachen aktualisiert. |

---

## 2. Dokumentierte fachlich fragwürdige Regeln (Ist-Verhalten)

Die folgenden Regeln wurden im bestehenden Code unverändert belassen und durch deterministische Tests als aktuelles Ist-Verhalten abgesichert (keine medizinische Empfehlung):

1. **Harte Obergrenze von 3.500 kcal/Tag (`CalorieCalculator.MAX_DAILY_TARGET_KCAL = 3500`)**:
   - Auch sehr große, schwere oder körperlich stark aktive Personen (z. B. 195 cm, 98 kg, Aktivitätsfaktor 1,55 + 600 Aktivkalorien) werden hart bei 3.500 kcal gedeckelt (`isCappedAtMax = true`).
2. **Fett-Untergrenze (45 g) und Kohlenhydrat-Restklammer (`coerceAtLeast(200)`) bei niedrigen Tageszielen**:
   - In `CalorieCalculator.calculate()` überschreibt die absolute Fett-Untergrenze von `45 g` (405 kcal) am weiblichen Sicherheitsboden (`1250 kcal`) die prozentuale 32-%-Obergrenze (`44 g`). Außerdem zwingt `remainingKcal = (targetKcal - proteinG * 4 - fatG * 9).coerceAtLeast(200)` mindestens 50 g Kohlenhydrate, sodass bei sehr engem Budget die Summe der Makro-Kalorien leicht über `targetKcal` liegen kann.
3. **Binäre Geschlechtsprüfung mit stiller männlicher Rückfall-Logik (`profile.sex == "FEMALE"`)**:
   - Jeder Wert außer exakt großgeschriebenem `"FEMALE"` (auch `"female"` oder neutrale/andere Angaben) fällt stillschweigend auf den männlichen Mifflin-St-Jeor-Offset (`+5.0`) und das männliche Tagesminimum (`1400 kcal`) zurück.
4. **Systemuhr-Abhängigkeit & festes Geburtsjahr-Fenster (`UserProfileEntity.calculateAgeFromIso`)**:
   - Die Methode liest direkt `Calendar.getInstance()` (keine injizierbare Uhr), akzeptiert nur Geburtsjahre `1915..2025` und verwirft berechnete Alter außerhalb `14..105` (Fallback auf `age.coerceIn(14, 100)`).
5. **Adaptives TDEE (`CalorieCalculator.computeAdaptiveInsight`) mit festem Faktor `7700 kcal/kg` und Zwei-Punkt-Differenz**:
   - Berechnet die Gewichtsänderung ausschließlich aus dem ersten und letzten Eintrag von `weights.takeLast(14)` statt einer Regression über alle Messpunkte und ist dadurch empfindlich gegenüber eintägigen Wasserschwankungen. Die Zeitspanne basiert auf `updatedAt`-Timestamps mit Fallback `(recentWeights.size - 1)`.
6. **Heuristische Mikronährstoff-Einheitenkonvertierung in `OpenFoodFactsClient`**:
   - `optMicroMg` multipliziert Werte `<= 10.0` mit `1000` (Annahme: Gramm -> Milligramm) und `optMicroUg` Werte `<= 0.1` mit `1_000_000`. Randwerte außerhalb dieser Schwellen können je nach Datenqualität von Open Food Facts falsch skaliert werden. `energy_100g / 4.184` setzt kJ voraus.
7. **Numerische Speicherung von `ml` in `FoodEntryEntity.portionGrams`**:
   - Flüssige Produkte (`unitSymbol = "ml"`) speichern die Portionsmenge numerisch in `portionGrams` und skalieren direkt über `amount / 100.0` gegen `per100ml`-Werte (1 ml wird numerisch wie 1 g behandelt; Dichtefaktoren werden nicht angewendet).

---

## 3. Isolierter Negativ- / Mutationsnachweis

Zur Bestätigung der Test-Wirksamkeit wurden lokal zwei isolierte Mutationen eingebracht, getestet und unmittelbar danach wieder zurückgesetzt:

1. **Kaputter Rechenfall** (`CalorieCalculator.kt`):
   - Mutation: Gewichtskoeffizient in Mifflin-St Jeor temporär von `10.0 * profile.weightKg` auf `9.0 * profile.weightKg` geändert.
   - Prüflauf: `./gradlew :app:testDebugUnitTest --tests com.example.CalorieCalculatorTest`
   - Ergebnis: **Fehlgeschlagen (`BUILD FAILED`)** — 5 von 10 Tests in `CalorieCalculatorTest` schlugen sofort mit `AssertionError` fehl.
   - Danach vollständig zurückgesetzt.
2. **Kaputter Korrektur-/Normalisierungsfall** (`LabelNutritionNormalizer.kt`):
   - Mutation: Unlesbares/fehlendes Fett (`draft.fat == null`) temporär still zu `0.0` koerziert (`(draft.fat ?: 0.0) * scaleTo100`) statt `null` zu erhalten.
   - Prüflauf: `./gradlew :app:testDebugUnitTest --tests com.example.UnitsPortionsAndLabelNormalizerTest`
   - Ergebnis: **Fehlgeschlagen (`BUILD FAILED`)** — `normalizing per serving in kJ and mg scales accurately to per 100 ml and preserves nulls` schlug sofort mit `AssertionError` fehl.
   - Danach vollständig zurückgesetzt.

---

## 4. Verifizierte CI-Kommandos (Endzustand)

Alle drei Prüfungen aus `.github/workflows/android-ci.yml` liefen nach dem Zurücksetzen der Mutationen erfolgreich durch:
- `./gradlew assembleDebug --stacktrace` — **BESTANDEN**
- `./gradlew :app:testDebugUnitTest --stacktrace` — **BESTANDEN (29 Tests, 0 Fehler, 0 übersprungen)**
- `./gradlew lintDebug --stacktrace` — **BESTANDEN**
