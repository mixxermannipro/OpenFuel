# Abnahmebericht: Android-7.0-Minimum (API 24), Release-Prüfung & transparente KI-Prüfung

Dieser Bericht dokumentiert die vollständige Umsetzung und Prüfung der beiden GitHub-Issues zu:
1. **Android-7.0-Mindestversion (API 24), ehrlicher README & Fail-Fast-Release-Prüfung**
2. **Transparenter KI-Prüfung, sauberer Trennung zwischen Einmal-Korrektur und Vorlage sowie KI-freiem Wiedereintragen aus „Zuletzt“**

---

## 1. Android 7.0 (API 24) Kompatibilität & README

### Gefundene und behobene API-24-Risiken
- **`HealthConnectManager.kt`**: Die Health-Connect-Bibliothek (`androidx.health.connect.client`) benötigt `minSdk 26` und nutzt `java.time.*`. Zuvor wurden `requiredPermissions` im Konstruktor direkt geladen. Alle direkten SDK- und `java.time.*`-Aufrufe wurden nun in ein `@RequiresApi(Build.VERSION_CODES.O) private object Api26HealthConnectImpl` isoliert und hinter `Build.VERSION.SDK_INT >= Build.VERSION_CODES.O` gekapselt.
- **`ProfileSubmenus.kt`**: `PermissionController.createRequestPermissionResultContract()` wurde in einen `@RequiresApi(Build.VERSION_CODES.O)`-Helper (`rememberHealthConnectPermissionTrigger`) ausgelagert, sodass Android-7.0/7.1-Geräte keinen `NoClassDefFoundError` oder `VerifyError` beim Öffnen des Profils auslösen können.

### Nachweis (Unit-Tests & CI-Emulator-Workflow)
- **Lokaler Robolectric-Nachweis auf API 24** (`app/src/test/java/com/example/Api24CompatibilityTest.kt`, `@Config(sdk = [24])`):
  - `HealthConnectManager safely degrades on Android 7 API 24 without loading API 26 classes` — **BESTANDEN** (`getStatus() == NOT_SUPPORTED`, `requiredPermissions.isEmpty()`, `hasAllPermissions() == false`, `readTodaySnapshot() == null`, `writeNutrition() == false`, `writeWeight() == false`).
  - `manual food logging and daily totals work offline on Android 7 API 24 without API key` — **BESTANDEN** (Room-Datenbank, manuelles Eintragen, Tagessummen und Favoriten funktionieren ohne API-Key und ohne Netzwerk).
- **CI-Emulator-Rauchtest** (`.github/workflows/emulator-smoke.yml`, nicht veröffentlichend):
  - Matrix auf **API 24 (Android 7.0)** und **API 35 (aktuelles Android)** mittels `reactivecircus/android-emulator-runner@v2`.
  - Baut `app-debug.apk`, installiert sie via `adb install -r`, startet `MainActivity`, prüft Prozess-Stabilität sowie `FATAL EXCEPTION`-Freiheit im `logcat` und lädt Log-Artefakte hoch.
  - Hinweis: In der lokalen Build-Umgebung stehen kein Emulator und kein `adb` zur Verfügung; der echte Emulator-Startlauf läuft automatisch im PR-CI-Workflow.
- **Ehrliche `README.md`**:
  - Platform-Badge und Kompatibilitätsabschnitt auf **Android 7.0+ (`minSdk 24`)** vereinheitlicht; klarer Hinweis, dass das optionale **Health Connect** erst ab **Android 8.0+ (API 26)** verfügbar ist.
  - Klare Trennung zwischen unsignierten/Debug-CI-Testdownloads (Workflow-Artefakte) und künftigen signierten öffentlichen Releases.

---

## 2. Release-Vorbereitung & isolierter Trockenlauf

### Implementierte Fail-Fast-Prüfungen
- **`scripts/verify_release.sh`**:
  - `--check-signing`: Bricht sofort mit Exit-Code `1` ab, wenn `KEYSTORE_PATH` (oder Datei), `STORE_PASSWORD`, `KEY_PASSWORD` oder Alias `upload` fehlen.
  - `--verify-apk <path> [--expected-min-sdk 24]`: Bricht sofort ab, wenn die APK fehlt oder leer ist; prüft via `aapt2 dump badging` (kompatibel mit `minSdkVersion:` und `sdkVersion:`) `packageName`, `versionCode`, `versionName` und `minSdkVersion == 24`; verifiziert die kryptografische Signatur via `apksigner verify --verbose --print-certs`.
  - `--verify-aab <path>`: Bricht sofort ab, wenn das AAB fehlt oder leer ist; prüft Signatur via `jarsigner -verify -strict`.
- **`.github/workflows/release.yml`**:
  - Führt `scripts/verify_release.sh --check-signing` **vor** dem Release-Build aus.
  - Entfernt stilles `|| true` beim Prüfen der Artefakte und verifiziert APK & AAB **vor** jedem Veröffentlichungsschritt (`softprops/action-gh-release@v2`).

### Protokoll der isolierten Prüfläufe (ohne Tag, ohne Publish, ohne produktiven Keystore)
1. **Negativtest 1 — Fehlende Signierkonfiguration**:
   - Befehl: `env -u KEYSTORE_PATH -u STORE_PASSWORD -u KEY_PASSWORD bash scripts/verify_release.sh --check-signing`
   - Ergebnis: **FEHLER wie erwartet (`EXIT_CODE=1`)** — meldet fehlende `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD` und bricht vor Build/Publish ab.
2. **Negativtest 2 — Fehlende APK**:
   - Befehl: `bash scripts/verify_release.sh --verify-apk /tmp/nonexistent-openfuel.apk --expected-min-sdk 24`
   - Ergebnis: **FEHLER wie erwartet (`EXIT_CODE=1`)** — `ERROR: Release APK is missing or empty`.
3. **Positiver isolierter Trockenlauf mit Wegwerf-Testschlüssel**:
   - Wegwerf-Keystore `/tmp/openfuel-disposable-test.jks` (RSA 2048, Alias `upload`, 1 Tag gültig) erzeugt.
   - `verify_release.sh --check-signing`: **OK**.
   - `./gradlew :app:assembleRelease`: **BUILD SUCCESSFUL** (inkl. `lintVitalRelease`).
   - `verify_release.sh --verify-apk app/build/outputs/apk/release/app-release.apk --expected-min-sdk 24`:
     - `packageName = com.aistudio.klarkal.vqmzpt`
     - `versionCode = 1`, `versionName = 1.0`
     - `minSdkVersion = 24`, `targetSdkVersion = 36`
     - `apksigner verify`: **Verifies** (`APK Signature Scheme v2: true`, 1 Signer, RSA 2048).
   - **Aufräumen bestätigt**: Wegwerf-Keystore `/tmp/openfuel-disposable-test.jks` und temporäres Verzeichnis `app/build/outputs/apk/release/` wurden unmittelbar per `trap EXIT` gelöscht. Es wurden **keine Tags, keine Releases, kein produktiver Keystore und keine Secrets** angelegt oder geändert.

---

## 3. Transparente KI-Prüfung, Vorlagen-Trennung & KI-freies Wiedereintragen

### Umgesetzte Verbesserungen
- **Eindeutige Herkunft & Annahmen neben den Werten (`AiModels.kt`, `AiServiceClient.kt`, `AiEstimationSheet.kt`)**:
  - `AiEstimatedItem` unterscheidet explizit zwischen `reusedSavedCorrection` („Eigener Wert (wiederverwendet)“), `editedInSession` („Nur für dieses Essen angepasst“), Datenbank/Etikett und neuer KI-Schätzung.
  - Eine kompakte Herkunfts-Übersicht steht direkt im Summenblock über den Makros, direkt neben den KI-Annahmen.
- **Zutaten & Portionen vor dem Speichern anpassbar mit Live-Summen (`AiEstimationSheet.kt`, `MainViewModel.kt`)**:
  - Portionsregler (`-10 g` / `+10 g` / direktes Zahlenfeld) sowie ausklappbarer Detail-Editor pro Zutat (Name, kcal/100g, P/K/F pro 100g) und „Zutat vor dem Speichern hinzufügen“ aktualisieren die Gesamtsumme sofort live.
- **Einmal-Korrektur standardmäßig getrennt von gespeicherten Vorlagen (`NutritionRepository.kt`, `MainViewModel.kt`, `AiEstimationSheet.kt`, `BreakdownAndDetailSheets.kt`)**:
  - Sowohl in der KI-Prüfung als auch in `EditFoodEntrySheet` gilt jede Bearbeitung standardmäßig **nur für dieses Essen** (`updateSavedTemplates = false` / `rememberCorrection = false`).
  - Ein expliziter Opt-in-Schalter (*„Auch als Vorlage für künftige Treffer speichern“*, standardmäßig AUS) aktualisiert bei Bedarf gezielt `ai_corrections`.
- **Komplette bestätigte KI-Mahlzeit unter „Zuletzt“ ohne KI neu eintragbar (`Entities.kt`, `AppDatabase.kt`, `NutritionRepository.kt`, `FoodSearchAndManualSheets.kt`)**:
  - Room-Schema von Version `5` auf `6` migriert (`MIGRATION_5_6`: Spalte `source` auf `favorite_foods`).
  - Beim Bestätigen einer mehrteiligen KI-Mahlzeit wird neben den Einzelzutaten eine kombinierte Mahlzeit (`source = PERSONAL`) ganz oben unter „Zuletzt“ gespeichert und lässt sich dort per 1-Tap komplett ohne KI-Aufruf wieder eintragen.
- **Manueller Weg ohne API-Key**:
  - Ohne hinterlegten API-Key bietet das KI-Sheet direkt den Button *„Ohne API-Key manuell eintragen“*, sodass manuelles Tracking jederzeit ohne Key funktioniert.

---

## 4. Automatisierte Testabdeckung (`./gradlew :app:testDebugUnitTest`)

Alle **36 Unit- & Robolectric-Tests** liefen vollständig lokal ohne echte API- oder Netzwerkaufrufe durch (`0 failed, 0 skipped`):

| Testklasse | Tests | Status | Abgedeckter Bereich |
| --- | ---: | --- | --- |
| `AiReviewAndTemplateSeparationTest` | 5 | BESTANDEN | Unterscheidung wiederverwendeter eigener Werte vs. neuer KI-Schätzung, Annahmen, Live-Summen bei Bearbeitung/Zutat, Schutz gespeicherter Vorlagen bei Einmal-Änderung vs. Opt-in, kombinierte Mahlzeit in „Zuletzt“ ohne KI, manuelles Eintragen ohne API-Key |
| `Api24CompatibilityTest` | 2 | BESTANDEN | API-24-Schutz für Health Connect (`NOT_SUPPORTED`, kein Crash) & lokales manuelles Eintragen auf Android 7.0 |
| `BarcodeAndPersonalProductTest` | 5 | BESTANDEN | Lokale Produkt-Priorität, Barcode-Überschreibung, Offline-Fallback |
| `CalorieCalculatorTest` | 10 | BESTANDEN | BMR/TDEE, Zielgrenzen, Sicherheitsuntergrenze |
| `NutritionTotalsAndReloggingTest` | 5 | BESTANDEN | Zwischensummen, Gestern kopieren, Undo, Rezept-Skalierung |
| `UnitsPortionsAndLabelNormalizerTest` | 7 | BESTANDEN | Einheitenumrechnung (`kcal`/`kJ`, `g`/`mg`), Portionsbasis |
| `ExampleRobolectricTest` & `ExampleUnitTest` | 2 | BESTANDEN | Basis-App-Initialisierung |
| **Gesamt** | **36** | **ALLE BESTANDEN** | **0 echte API-Aufrufe, 6/6 Sprachdateien konsistent (je 416 Strings)** |
