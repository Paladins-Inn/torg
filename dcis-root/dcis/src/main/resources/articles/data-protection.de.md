---
title: 'Datenschutzerklärung für den Discord-Bot „Torg Codex“'
id: e2f4b6a0-6c1d-4f0e-9a51-7d3c2b8a1f10
---

**Hinweis:** Nur diese deutsche Fassung ist rechtlich verbindlich. Die [englische Übersetzung](/articles/data-protection?lang=en) wird nur als Annehmlichkeit angeboten.

Stand: 13. Dezember 2026

Diese Datenschutzerklärung informiert dich darüber, welche personenbezogenen Daten verarbeitet werden, wenn du den
Discord-Bot „Torg Codex“ (im Folgenden „Bot“) nutzt, zu welchen Zwecken das geschieht und welche Rechte du nach der
Datenschutz-Grundverordnung (DSGVO) hast.
Sie gilt nur für den Bot.
Für Discord selbst gilt die Datenschutzerklärung von Discord, für DriveThruRPG die Datenschutzerklärung von
DriveThruRPG.

## Verantwortlicher

Verantwortlich im Sinne von Art. 4 Nr. 7 DSGVO ist:

Kaiserpfalz EDV-Service, Inhaber Roland T. Lichti\
Darmstädter Str. 12, 64625 Bensheim, Deutschland\
E-Mail: rlichti@kaiserpfalz-edv.de

Einen Datenschutzbeauftragten haben wir nicht benannt, weil keine gesetzliche Pflicht dazu besteht (Art. 37 DSGVO,
§ 38 BDSG).
Bei Fragen zum Datenschutz wende dich bitte an die oben genannte Adresse.

## Grundsätze

Der Bot ist so gebaut, dass er so wenig Daten wie möglich verarbeitet:

* Dein DriveThruRPG-API-Key wird **nie gespeichert**. Er wird einmal an DriveThruRPG übermittelt, um deine
  Bibliothek zu lesen, und danach verworfen.
* Der Bot hat **keine eigene Datenbank** für Discord-Nutzer. Alles, was zu deiner Anmeldung gehört, liegt nur im
  Arbeitsspeicher des Servers und verschwindet spätestens nach 12 Stunden, bei `/codex logout` oder bei einem
  Neustart des Dienstes.
* Deine Discord-Nutzerkennung, dein API-Key und deine DriveThruRPG-Zugangstokens erscheinen *weder in Protokollen noch in
  Metriken*.

## Welche Daten wir verarbeiten

### Daten, die Discord bei jedem Befehl übermittelt

Wenn du einen Befehl des Bots verwendest (zum Beispiel `/codex show`), übermittelt Discord eine sogenannte
Interaktion an unseren Server. Sie enthält:

* deine Discord-Nutzerkennung (User-ID) und deinen Benutzernamen,
* die Kennung des Servers (Guild), falls du den Bot in einem Server-Kanal benutzt,
* den Befehl und die eingegebenen Optionen (zum Beispiel Bereich, Name des Eintrags, Suchtext),
* ein Antwort-Token, mit dem der Bot dir antworten kann; Discord begrenzt seine Gültigkeit auf 15 Minuten.

**Zweck:** Beantwortung deines Befehls.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO (Erbringung des von dir angeforderten Dienstes nach den
[Nutzungsbedingungen](/articles/terms-of-service)).\
**Speicherdauer:** Benutzername, Server-Kennung und Antwort-Token werden nicht gespeichert, sondern nur für die
Beantwortung des Befehls verwendet. Zur Nutzerkennung siehe die folgenden Abschnitte.

Jede Interaktion ist von Discord signiert. Der Bot prüft diese Signatur und verwirft Anfragen, die nicht von Discord
stammen oder älter als fünf Minuten sind.

### Registrierung mit deinem DriveThruRPG-API-Key

Mit `/codex register` gibst du in einem privaten Formular deinen DriveThruRPG-API-Key ein.
Der Bot übermittelt den Key einmalig an DriveThruRPG und erhält dafür ein zeitlich begrenztes Zugangstoken.
Mit diesem Token liest er die Liste deiner gekauften Produkte und ermittelt daraus, welche Publikationen des Torg
Codex für dich freigeschaltet sind.

Dabei entstehen folgende Daten, die **ausschließlich im Arbeitsspeicher** gehalten werden:

* **Daten:** Zuordnung deiner Discord-Nutzerkennung zu deinem DriveThruRPG-Zugangstoken (ohne API-Key), deiner DriveThruRPG-Kundennummer und der Liste deiner freigeschalteten Publikationen\
  **Zweck:** Damit der Bot dir die Inhalte zeigt, die du besitzt, ohne dass du dich bei jedem Befehl neu anmelden musst.\
  **Speicherdauer:** Höchstens 12 Stunden; sofort gelöscht bei `/codex logout` oder einem Neustart des Dienstes.

* **Daten:** Die Produkt-Nummern deiner DriveThruRPG-Bibliothek und deine Kundennummer, abgelegt unter einem SHA-256-Fingerabdruck deines API-Keys. Aus dem Fingerabdruck lässt sich der Key nicht zurückrechnen.\
  **Zweck:** Damit die Bibliothek nicht bei jeder Anmeldung neu von DriveThruRPG geladen werden muss. Dieser Zwischenspeicher wird mit dem Web-Reader des Torg Codex geteilt.\
  **Speicherdauer:** Höchstens 12 Stunden oder bis zu einem Neustart des Dienstes.

Dein API-Key selbst wird weder im Arbeitsspeicher aufbewahrt noch auf einen Datenträger geschrieben, protokolliert
oder an andere Stellen als DriveThruRPG übermittelt.

**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO.

### Kurzlebige Daten zum Schutz und zur Beschleunigung des Dienstes

* **Daten:** Deine Discord-Nutzerkennung mit einem Zähler deiner Befehle\
  **Zweck:** Begrenzung auf eine bestimmte Zahl von Befehlen pro Minute, um Missbrauch und Überlastung zu verhindern.\
  **Speicherdauer:** Eine Minute.

* **Daten:** Deine Discord-Nutzerkennung mit den Namen der Einträge, die du lesen darfst\
  **Zweck:** Schnelle Namensvorschläge während der Eingabe (Autovervollständigung).\
  **Speicherdauer:** Zwei Minuten; sofort gelöscht bei `/codex logout` oder einer neuen Registrierung.

**Rechtsgrundlage:** Art. 6 Abs. 1 lit. f DSGVO.
Unser berechtigtes Interesse liegt im sicheren, stabilen und schnellen Betrieb des Dienstes.

### Technische Protokolle und Metriken

Für den sicheren Betrieb protokolliert der Server technische Ereignisse, zum Beispiel Zeitpunkt, aufgerufene
Schnittstelle, Antwortstatus, Bearbeitungsdauer und eine zufällige Trace-Kennung.
Diese Protokolle enthalten **keine** Discord-Nutzerkennungen, Benutzernamen, API-Keys, Zugangstokens und keine Liste
deiner Publikationen.
Die Anfragen an den Bot sendet Discord von seinen eigenen Servern, deine IP-Adresse erreicht uns dabei nicht.

Zusätzlich erfasst der Server zusammengefasste Betriebskennzahlen (Metriken), zum Beispiel die Anzahl der Befehle je
Befehlsart. Sie enthalten keine personenbezogenen Daten.

**Rechtsgrundlage:** Art. 6 Abs. 1 lit. f DSGVO (Sicherheit, Fehleranalyse und Stabilität des Dienstes).\
**Speicherdauer der Protokolle:** [Aufbewahrungsdauer der Protokolle eintragen, z. B. 14 Tage].

## Antworten in Server-Kanälen

Wenn du `/codex show` in einem Server-Kanal benutzt, veröffentlicht der Bot dort für alle Mitglieder des Kanals die
Vorderseite der Karte (Name, Art, Kosmos, Werte) zusammen mit einer Erwähnung, wer den Eintrag abgefragt hat.
Die vollständige Karte siehst nur du.
Diese Nachricht wird von Discord gespeichert und ist für die Mitglieder des Kanals sichtbar, bis sie gelöscht wird.
Für die Speicherung und Löschung solcher Nachrichten gelten die Regeln von Discord und die Einstellungen des
jeweiligen Servers.
Wenn du das nicht möchtest, benutze den Bot in einer Direktnachricht.

## Empfänger

Deine Daten werden an folgende Empfänger übermittelt, soweit das für den Dienst nötig ist:

* **Discord** (Discord Inc., USA, bzw. die in der Discord-Datenschutzerklärung für deinen Wohnsitz genannte
  Gesellschaft): Discord übermittelt die Interaktionen an den Bot und stellt dessen Antworten zu. Discord ist dafür
  selbst verantwortlich.
* **DriveThruRPG** (Betreiber der Plattform DriveThruRPG, USA): Empfänger deines API-Keys bei der Registrierung und
  Quelle deiner Bibliotheksdaten. DriveThruRPG ist dafür selbst verantwortlich.
** **[Hosting-Anbieter mit Anschrift eintragen]*: Betrieb der Server, auf denen der Bot läuft, als Auftragsverarbeiter nach Art. 28 DSGVO.

Eine Weitergabe an andere Dritte, zu Werbezwecken oder ein Verkauf deiner Daten findet nicht statt.

## Übermittlung in Drittländer

Discord und DriveThruRPG haben ihren Sitz in den USA.
Für Unternehmen, die nach dem EU-US Data Privacy Framework zertifiziert sind, besteht ein Angemessenheitsbeschluss
der Europäischen Kommission (Art. 45 DSGVO).
Soweit ein Empfänger nicht zertifiziert ist, erfolgt die Übermittlung, weil sie für die Erbringung des von dir
angeforderten Dienstes erforderlich ist (Art. 49 Abs. 1 lit. b DSGVO): Ohne Übermittlung an Discord kann der Bot nicht
antworten, ohne Übermittlung an DriveThruRPG kann er deine Bibliothek nicht lesen.

## Pflicht zur Bereitstellung

Die Nutzung des Bots ist freiwillig.
Ohne Registrierung zeigt der Bot nur die kostenlosen Inhalte des Grundregelwerks.
Wenn du deinen API-Key nicht angibst, kann der Bot deine gekauften Publikationen nicht freischalten.

## Keine automatisierte Entscheidung und kein Profiling

Der Bot prüft automatisch, ob du eine Publikation besitzt, und zeigt dir dementsprechend den Inhalt oder einen Hinweis
auf die benötigte Publikation.
Das ist keine Entscheidung mit rechtlicher Wirkung im Sinne von Art. 22 DSGVO.
Ein Profiling findet nicht statt.

## Deine Rechte

Du hast nach der DSGVO folgende Rechte:

* **Auskunft** über die zu dir verarbeiteten Daten (Art. 15 DSGVO),
* **Berichtigung** unrichtiger Daten (Art. 16 DSGVO),
* **Löschung** (Art. 17 DSGVO): Mit `/codex logout` löschst du deine Anmeldung sofort selbst,
* **Einschränkung der Verarbeitung** (Art. 18 DSGVO),
* **Datenübertragbarkeit** (Art. 20 DSGVO),
* **Widerspruch** gegen Verarbeitungen auf Grundlage von Art. 6 Abs. 1 lit. f DSGVO aus Gründen, die sich aus deiner
  besonderen Situation ergeben (Art. 21 DSGVO).

Da der Bot Daten nur kurzzeitig im Arbeitsspeicher hält, liegen zum Zeitpunkt deiner Anfrage oft keine Daten mehr zu
dir vor.
Für Anfragen schreib uns an rlichti@kaiserpfalz-edv.de.

Du hast außerdem das Recht, dich bei einer Datenschutz-Aufsichtsbehörde zu beschweren (Art. 77 DSGVO), insbesondere in
dem Mitgliedstaat deines Aufenthaltsorts, deines Arbeitsplatzes oder des mutmaßlichen Verstoßes.
Für uns zuständig ist:

Der Hessische Beauftragte für Datenschutz und Informationsfreiheit\
Gustav-Stresemann-Ring 1, 65189 Wiesbaden\
<https://datenschutz.hessen.de>

## Datensicherheit

Die Verbindung zwischen Discord und dem Bot sowie zwischen dem Bot und DriveThruRPG ist per TLS verschlüsselt.
Der Bot nimmt nur Anfragen an, die Discord signiert hat.
Anmeldedaten werden nicht dauerhaft gespeichert.
Wenn du deinen API-Key versehentlich öffentlich gepostet hast, erzeuge bitte bei DriveThruRPG einen neuen Key; der
alte ist dann ungültig.

## Minderjährige

Der Bot richtet sich an Nutzer, die Discord nach den Discord-Bedingungen nutzen dürfen.
Wir verarbeiten nicht wissentlich Daten von Kindern unter 16 Jahren ohne Einwilligung der Sorgeberechtigten
(Art. 8 DSGVO).

## Änderungen dieser Datenschutzerklärung

Wir passen diese Datenschutzerklärung an, wenn sich der Bot oder die Rechtslage ändert.
Es gilt jeweils die hier veröffentlichte Fassung; das Datum oben zeigt den Stand.
