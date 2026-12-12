# Security Policy

## Unterstützte Versionen

OpenFuel ist in aktiver Entwicklung. Sicherheitsfixes gibt es immer für die neueste Version auf dem `main`-Branch.

| Version | Unterstützt |
| ------- | ----------- |
| Neueste (`main`) | Ja |
| Ältere Stände | Nein |

## Sicherheitslücke melden

Bitte melde Sicherheitslücken **nicht** über öffentliche Issues.

Nutze stattdessen die private Meldung auf GitHub: Repository → **Security** → **Report a vulnerability**. So bleibt die Lücke geheim, bis ein Fix bereitsteht.

Bitte beschreibe in deiner Meldung:

- Was die Lücke ist und wo sie im Code liegt
- Wie sie sich ausnutzen lässt (Schritte zur Reproduktion)
- Welche Auswirkungen sie hat, zum Beispiel Zugriff auf API-Keys oder lokale Daten
- Falls vorhanden: einen Vorschlag für den Fix

Du bekommst so schnell wie möglich eine Rückmeldung. Nach dem Fix wird die Lücke im [CHANGELOG](CHANGELOG.md) dokumentiert, auf Wunsch mit Nennung deines Namens.

## Sicherheitsprinzipien von OpenFuel

- **Kein Server, kein Account:** Es gibt keine zentrale Datenbank, die geleakt werden könnte.
- **API-Keys** werden AES-256-verschlüsselt im Android Keystore gespeichert, nie im Klartext angezeigt und niemals an andere Dienste als den gewählten KI-Anbieter gesendet.
- **Keine Analytics, kein Tracking, keine Werbung:** Die App sendet keine Nutzungsdaten.
- **Netzwerk nur auf Wunsch:** Nur die KI-Schätzung (an den vom Nutzer gewählten Anbieter) und die Open-Food-Facts-Abfrage brauchen eine Verbindung.
- **Keine Geheimnisse im Repository:** API-Keys und persönliche Daten gehören nie in den Code oder in Commits.
