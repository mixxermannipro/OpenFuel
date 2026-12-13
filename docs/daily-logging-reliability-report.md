# OpenFuel – Abnahme- und Änderungsbericht: Tägliches Eintragen, Zuverlässigkeit & KI-Anbieter

Stand: Verifiziert per `./gradlew :app:testDebugUnitTest --console=plain` (JVM + Robolectric API 24 & API 35, ohne echte Netz-/API-Aufrufe) sowie `compile_applet`.
Issues #6–9 blieben unverändert aktiv; alle bestehenden Tests laufen ohne Regression weiter grün.

---

## 1. Start, Navigation & optionale Ziele

- **Lücke:** Erststart blockierte bisher über verpflichtendes Onboarding und vorausgefüllte Ziel-/Adaptivwerte; „Heute“ zeigte Ziel-/Restwerte auch ohne aktives Ziel; der `+`-Button startete nicht zuerst mit „Zuletzt“ & „Favoriten“ ohne vorzeitigen Kamera-/Netzstart.
- **Änderung:**
  - Direkteinstieg auf **„Heute“** ohne Konto, API-Key, Profil, Kalorienziel oder Berechtigungen (`UserProfileEntity.goalEnabled = false`, `adaptiveEnabled = false`); bestehende Nutzer behalten ihr Ziel bei Room-Migration `6 → 7` (`goalEnabled = 1`).
  - Ziel, Restwert und Ziel-Linie erscheinen erst nach expliziter Aktivierung (auch im Homescreen-Widget `OpenFuelWidgetProvider`, das ohne aktives Ziel eingetragene kcal & bekannte Proteine zeigt); leerer Tag zeigt **„Noch nichts eingetragen“**; Datumswechsel mit 1-Tipp-Rücksprung zu heute.
  - Zentrales `+` öffnet zuerst **„Zuletzt“** und **„Favoriten“** (1-Tipp ohne KI-Aufruf) neben Suche, Barcode, Foto, Text/Sprache und Manuell – ohne vorzeitigen Kamera- oder Netzstart.
- **Test:** `DailyLoggingReliabilityApi24Test` & `DailyLoggingReliabilityApi35Test` (`directToTodayDefaults_noGoalPrefilled_andManualLoggingWorksWithoutKeyOrProfile`, `saveEditDeleteUndo_andOneTapRecentRelogWithoutAi`, `migration6To7_preservesExistingUserGoalEnabled_andUpgradesEntriesCleanly`).
- **Ergebnis:** Bestanden auf API 24 & API 35.
- **noch ungeprüft:** Visuelle Prüfung der Startansicht, des Widgets und der Bottom-Bar auf einem echten Gerät / Emulator (Light/Dark, Schriftgröße).

---

## 2. Einheitlicher Prüfschritt, Einheiten-/Portionsmathematik & Speicherschutz

- **Lücke:** Unterschiedliche Eingabewege wichen in der Prüfung ab; Dezimalkomma, strikte Trennung von `g` und `ml`, `Stück`-Umrechnung und fehlende (`null`) statt genullter Makros waren nicht zentral abgesichert; doppeltes Tippen auf „Speichern“ und ungesicherter Entwurfs-Abbruch/Mitternachts-Umdatierung waren anfällig.
- **Änderung:**
  - Deterministischer `PortionCalculator` mit Basis **„Pro 100 g/ml“** vs. **„Für meine Portion“**, Dezimalkomma-Eingabe, strikter `g`≠`ml`-Validierung, Pflicht-Umrechnung bei `Stück` und voller `Double`-Präzision (Rundung erst in der Anzeige).
  - Unbekannte Makros bleiben `null` / `–` (Room-Migration `6 → 7`: `unitSymbol`, `proteinUnknown`, `carbsUnknown`, `fatUnknown`, `gramsPerPiece`).
  - Einheitlicher Prüfschritt mit Verwerfen-Dialog (*„Weiter bearbeiten“* / *„Verwerfen“*), Speicherschutz (`isSavingEntry`) inkl. Sheet-Schließen erst nach bestätigtem Room-Persist sowie Beibehaltung von `targetDate` im KI-Entwurf über Neustart/Mitternacht ohne stilles Speichern.
- **Test:** `PortionCalculatorAndProviderCatalogTest` (inkl. `250 kcal & 10 g Protein / 100 g` bei `60 g` = `150 kcal & 6 g Protein`, Dezimalkomma, `g`/`ml`-Mismatch, `Stück` mit/ohne Umrechnung), `DailyLoggingReliabilityApi24Test` & `Api35Test` (`doubleTapSaveGuard_insertsExactlyOneEntry`, `aiDraft_preservesTargetDateAcrossRestartAndMidnightWithoutSilentSave`, `aiErrors_invalidKey_rateLimit_andTimeout_preserveDraftAndNeverSilentlySave`).
- **Ergebnis:** Bestanden (JVM, API 24 & API 35).
- **noch ungeprüft:** Interaktiver UI-Klicktest für Doppel-Tipp auf „Speichern“ und Tastatur-Insets (`imePadding()`) auf einem Gerät.

---

## 3. Suche, Barcode, Etikett-Fallback & Rezepte

- **Lücke:** Suche und Barcode unterschieden „Kein Treffer“, „Offline“ und „Verbindungsfehler“ nicht eindeutig; Rezepte zeigten keine Pro-Portion-Vorschau vor dem Eintragen.
- **Änderung:**
  - Typisierte Rückgaben `BarcodeLookupOutcome` (`Found`, `NotFound`, `Offline`, `NetworkError`) und `RemoteSearchStatus` (`OFFLINE`, `NETWORK_ERROR`, `OK`) mit getrennten Hinweistexten.
  - Eigene bestätigte Barcode-Produkte behalten offline höchste Priorität; Etikett-Fallback bleibt unverändert erhalten.
  - Rezepte zeigen vor dem Eintragen die berechneten Nährwerte pro gewählter Portion; bereits geloggte Einträge bleiben unveränderlich, wenn Produkte oder Rezepte später geändert/gelöscht werden.
- **Test:** `DailyLoggingReliabilityApi24Test` & `Api35Test` (`barcodeAndSearch_distinguishNotFound_Offline_andNetworkError_andPreferPersonalProduct`, `historicalEntriesRemainImmutableWhenPersonalProductOrRecipeChangesOrIsDeleted`) sowie bestehende `BarcodeAndPersonalProductTest`.
- **Ergebnis:** Bestanden auf API 24 & API 35.
- **noch ungeprüft:** Echter Barcode-Kamera-Scan im Flugzeugmodus vs. Online-Netz auf Hardware/Emulator.

---

## 4. Verlauf, Datenschutz, Health Connect & Backup/Löschen

- **Lücke:** Verlaufsdurchschnitt erklärte die Tagesbasis nicht explizit und blendete Ziellinien bei deaktiviertem Ziel nicht aus; Text/Sprache-KI fehlte ein expliziter Vorab-Datenschutzhinweis; JSON-Import hatte keinen Vorschau-/Merge-Standard; es fehlte eine klare Funktion „Lokale Daten löschen“.
- **Änderung:**
  - Vergangene Tage aus dem Verlauf direkt öffne- und bearbeitbar; ehrlicher Durchschnitt **„Ø aus X von 7/30 erfassten Tagen · fehlende Tage zählen nicht als 0“** (auch über Wochen-/Monatswechsel); Ziellinie und Zielhinweise nur bei aktivem Ziel; keine Schuld-/Streak- oder Medizin-Hinweise.
  - Vorab-Hinweis vor dem Senden an den gewählten KI-Anbieter für Foto, Etikett **und** Text/Sprache; externe Open-Food-Facts-Barcode-Abfrage separat erklärt; `klarkal_secure_vault.xml` zusätzlich in `data_extraction_rules.xml` & `backup_rules.xml` vom Android-Systembackup ausgeschlossen.
  - Health Connect zeigt erteilte Lese-/Schreibrechte und erkennt entzogene Berechtigungen.
  - Backup trennt JSON und CSV, prüft & zeigt Vorschau vor dem Import, nutzt standardmäßig **Zusammenführen (Merge, 0 Duplikate)**, überschreibt nur bei explizitem **Ersetzen**, lässt Daten bei defektem JSON unberührt, exportiert niemals API-Keys und bietet **„Lokale Daten löschen“** mit Bestätigungsdialog.
- **Test:** `DailyLoggingReliabilityApi24Test` & `Api35Test` (`historyAverage_excludesMissingDays_andNeverDividesByFullWindow`, `weekAndMonthRollover_excludesMissingDaysFromAverage`, `backupJson_neverLeaksApiKeys_supportsMergeReplaceAndCorruptSafety_andDeleteAllLocalData`).
- **Ergebnis:** Bestanden auf API 24 & API 35.
- **noch ungeprüft:** Echter Health-Connect-Systemberechtigungsdialog inkl. Laufzeit-Entzug und Android-Keystore-Hardwareverschlüsselung auf physischem Gerät (Robolectric stellt keinen Hardware-`AndroidKeyStore` bereit).

---

## 5. Erweiterte BYOK-KI-Anbieter (12 Anbieter inkl. OpenRouter & Custom API)

- **Lücke:** Bisher standen nur Google Gemini und Groq zur Verfügung.
- **Änderung:**
  - Erweiterung auf **12 BYOK-Anbieter** über 3 Protokolle (`GOOGLE_GEMINI`, `ANTHROPIC_MESSAGES`, `OPENAI_COMPATIBLE`):
    1. **Google AI Studio (Gemini)**
    2. **OpenRouter** (inkl. `HTTP-Referer`/`X-Title`, `:free`- & Vision-Erkennung)
    3. **OpenAI** (GPT-4o / GPT-4.1 / o-Serie)
    4. **Anthropic (Claude)** (native `/v1/messages` API)
    5. **Groq**
    6. **Mistral AI** (inkl. HTTP-400-Retry ohne `response_format`)
    7. **Together AI**
    8. **Fireworks AI**
    9. **DeepSeek**
    10. **xAI (Grok)**
    11. **Cerebras**
    12. **Custom OpenAI-kompatibel** (Ollama, LiteLLM, LM Studio, Self-Hosted – konfigurierbare Base-URL, optionaler API-Key ab 4 Zeichen oder leer, direkte Modell-ID-Eingabe, lokale Loopback-Adressen `127.0.0.1`/`localhost` auch offline erreichbar)
  - Pro-Anbieter getrennte Speicherung von API-Key (`SecureApiKeyVault`), Modellauswahl und 24h-Modellcache; `README.md` auf aktuellen Stand aktualisiert.
- **Test:** `PortionCalculatorAndProviderCatalogTest` (`aiProviderCatalog_supportsTwelveProvidersWithExpectedProtocolsAndDefaults`) sowie `DailyLoggingReliabilityApi24Test` & `Api35Test` (`expandedAiProviders_openRouter_anthropic_mistralRetry_andCustomOllama_workDeterministicallyWithoutRealNetwork` via deterministischem OkHttp-Interceptor ohne echte Netzaufrufe).
- **Ergebnis:** Bestanden auf API 24 & API 35.
- **noch ungeprüft:** Live-End-to-End-Abruf gegen reale Drittanbieter-Endpunkte mit echten Produktiv-Keys (bewusst außerhalb automatisierter Tests).

---

## 6. Barrierefreiheit, reduzierte Bewegung & Lokalisierung

- **Lücke:** Systemweite Animationseinstellung (`ANIMATOR_DURATION_SCALE == 0`) wurde nicht berücksichtigt; einige Touch-Ziele lagen unter `48 dp`; neue Texte fehlten in den 6 Sprachdateien.
- **Änderung:**
  - `LocalReducedMotion` eingeführt und in Glass-/Sheet-/Navigations-Animationen berücksichtigt.
  - Touch-Ziele auf mindestens `48 dp`, Kontrast-/TalkBack-Semantik (inkl. Diagramm-Beschreibungen) und `imePadding()` in Eingabedialogen ergänzt.
  - Alle neuen String-Ressourcen vollständig in `values` (DE), `values-en`, `values-es`, `values-fr`, `values-it` und `values-tr` gepflegt.
- **Test:** `compile_applet` (Resource-Merge & Kompilierung für alle 6 Locales) + Robolectric API 24 & API 35.
- **Ergebnis:** Kompilierung und Tests erfolgreich.
- **noch ungeprüft:** Manuelle TalkBack-Fokusreihenfolge, Screenreader-Ansagen, Dark/Light-Kontrast-Review und 200%-Schriftgröße auf echtem Android-Gerät.

---

## 7. Umgebungsbedingte Einschränkungen (noch ungeprüft)

- **Git-Metadaten:** In der bereitgestellten Container-Arbeitsumgebung liegt kein `.git`-Verzeichnis vor; Branch- und Commit-Status konnten daher nicht per `git` geprüft werden.
- **Kein Emulator / ADB im Container:** Live-Kamera (Foto/Barcode/Etikett), Health-Connect-Systemdialog, echte AndroidKeyStore-Hardwarebindung sowie manuelle TalkBack-/Kontrast-/Großschrift-Prüfungen auf API 24 & API 35 sind auf einem physischen Gerät oder im CI-Emulator-Workflow gegenzuprüfen.
