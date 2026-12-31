---
title: 'Datenschutzerklärung der Torg-Plattform'
id: e2f4b6a0-6c1d-4f0e-9a51-7d3c2b8a1f10
---

**Hinweis:** Nur diese deutsche Fassung ist rechtlich verbindlich. Die [englische Übersetzung](/articles/data-protection?lang=en) wird nur als Annehmlichkeit angeboten.

Stand: 31. Dezember 2026

Diese Datenschutzerklärung informiert dich darüber, welche personenbezogenen Daten verarbeitet werden, wenn du die
Dienste der Torg-Plattform nutzt, zu welchen Zwecken das geschieht und welche Rechte du nach der
Datenschutz-Grundverordnung (DSGVO) hast.

Sie gilt für alle Dienste der Torg-Plattform:

* den **Torg Codex**, ein Nachschlagewerk für das Rollenspiel *Torg Eternity*, mit seinem Web-Reader, seiner
  Lese-Schnittstelle (API) und dem Discord-Bot „Torg Codex“ (im Folgenden „Bot“),
* das **Delphi Council Information System (DCIS)**, die Verwaltung der gemeinsamen Kampagne mit Fraktionen,
  Agenten, Missionen, Briefings, Debriefs, Berichten und Notizen an Agenten,
* **Core Earth News (CEN)**, ein Nachrichtenportal, das über die Ereignisse der gemeinsamen Kampagne berichtet.

Weitere Dienste, zum Beispiel Torgen, nehmen wir in diese Datenschutzerklärung auf, bevor sie in Betrieb gehen.
Für Discord gilt die Datenschutzerklärung von Discord, für DriveThruRPG die Datenschutzerklärung von DriveThruRPG.
Die [Nutzungsbedingungen](/articles/terms-of-service) regeln die Nutzung der Plattform, das
[Impressum](/articles/imprint) nennt den Anbieter.

## Verantwortlicher

Verantwortlich im Sinne von Art. 4 Nr. 7 DSGVO ist:

Kaiserpfalz EDV-Service, Paladins Inn\
Inhaber Roland T. Lichti\
Darmstädter Str. 12, 64625 Bensheim, Deutschland\
E-Mail: info@paladins-inn.de

Einen Datenschutzbeauftragten haben wir nicht benannt, weil keine gesetzliche Pflicht dazu besteht (Art. 37 DSGVO,
§ 38 BDSG).
Bei Fragen zum Datenschutz wende dich bitte an die oben genannte Adresse.

## Grundsätze

Die Plattform ist so gebaut, dass sie so wenig Daten wie möglich verarbeitet:

* Lesen ist ohne Anmeldung möglich.
  Der Torg Codex zeigt ohne Anmeldung die kostenlosen Inhalte, das DCIS die öffentlichen Daten der Kampagne.
  Core Earth News zeigt alle veröffentlichten Artikel ohne Anmeldung.
* Zugangsdaten werden **nur verschlüsselt** gespeichert, Passwörter gar nicht.
  Deinen DriveThruRPG-API-Key speichern wir nur, wenn du ihn selbst in deinem Nutzerprofil hinterlegst, und dann nur
  verschlüsselt.
  Von den API-Keys eines Nutzerprofils speichern wir nur einen schlüsselgebundenen Prüfwert (Digest), nie den Key selbst.
* Meldest du dich beim Torg Codex nur mit deinem DriveThruRPG-API-Key an, legt der Torg Codex für dich **kein Konto**
  an.
  Deine Anmeldung im Web-Reader und im Bot liegt dann nur im Arbeitsspeicher und im Sitzungsspeicher unserer Server.
* Meldest du dich über den Anmeldedienst an, legen der Torg Codex, das DCIS und Core Earth News jeweils ein
  Nutzerprofil für dich an.
  Deine E-Mail-Adresse, deine Discord-ID und, falls du ihn hinterlegst, dein DriveThruRPG-API-Key sind darin
  verschlüsselt gespeichert.
* Core Earth News darf deinen Agenten **nur mit deiner Einwilligung** nennen.
  Sie ist ausgeschaltet, bis du sie im DCIS erteilst (siehe „Deine Einwilligung: dein Agent in Core Earth News“).
* Wir setzen keine Cookies oder Werkzeuge zur Analyse, zur Werbung oder zur Verfolgung deines Verhaltens ein.
* API-Keys, Zugangstokens, die Kennung deiner Sitzung und die Liste deiner Publikationen erscheinen *weder in
  Protokollen noch in Metriken*.

## Hosting

Alle Dienste der Plattform laufen auf Servern der Hetzner Online GmbH, Industriestr. 25, 91710 Gunzenhausen,
Deutschland.
Hetzner betreibt diese Server für uns als Auftragsverarbeiter nach Art. 28 DSGVO.
Mit Hetzner besteht ein Vertrag zur Auftragsverarbeitung (AV-Vertrag) vom 22.12.2026 mit den technischen und
organisatorischen Maßnahmen (TOM).
Die Server stehen in den Rechenzentren in Falkenstein (Deutschland) und in Finnland.
Dort liegen auch die Datenbanken, die Sitzungsspeicher und die Protokolle.

Der Anmeldedienst, über den du dich mit einem Nutzerprofil beim DCIS, beim Torg Codex und bei Core Earth News
anmeldest, ist das Identitäts- und Zugriffsverwaltungssystem (IAM-System, Keycloak) von pandur.org.
Dein Konto dort ist ein registrierter Account (siehe „Anmeldung über den Anmeldedienst“).

## Aufruf der Webseiten und Schnittstellen

### Verbindungsdaten

Wenn du eine Seite oder eine Schnittstelle der Plattform aufrufst, übermittelt dein Gerät technisch notwendige Daten,
zum Beispiel deine IP-Adresse, die aufgerufene Adresse, Datum und Uhrzeit, die bevorzugte Sprache und die Kennung
deines Browsers.

**Zweck:** Auslieferung der angeforderten Inhalte und sicherer Betrieb.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO, soweit du einen Dienst nach den Nutzungsbedingungen nutzt, im Übrigen
Art. 6 Abs. 1 lit. f DSGVO (sicherer und stabiler Betrieb).\
**Speicherdauer:** Die Anwendungen der Plattform schreiben deine IP-Adresse nicht in ihre Protokolle.
Der Ingress, der die Anfragen an die Anwendungen weiterleitet, protokolliert IP-Adressen, um technische Störungen zu
beheben. Wir löschen diese Protokolle nach 90 Tagen.
Derzeit führen wir keine dauerhaft gespeicherten Protokolle.

### Cookies und Speicher im Browser

Beim ersten Besuch fragt dich jeder Dienst, welche optionalen Cookies er setzen darf.
Vor deiner Entscheidung setzt er keines davon.
Deine Auswahl kannst du jederzeit in den [Cookie-Einstellungen](/torg/cookies?returnTo=/articles/data-protection) ändern
oder widerrufen; der Link steht auch am Ende jeder Seite.
Mit einem Nutzerprofil findest du sie dort im Tab **Cookie-Einstellungen**.

**Notwendige Cookies und Browserspeicher** braucht der Dienst, um zu funktionieren.
Du kannst sie nicht abschalten:

* **Daten:** Sitzungs-Cookie mit einer zufälligen Sitzungskennung\
  **Zweck:** Damit der Server deine Anmeldung und deine Auswahl (zum Beispiel die Fraktion im DCIS oder die Zahl der
  Zeilen einer Tabelle im Torg Codex) von Seite zu Seite erkennt, und zum Schutz von Formularen gegen gefälschte
  Anfragen.
  Beim reinen Lesen ohne Anmeldung legen der Torg Codex und Core Earth News keine Sitzung an.\
  **Speicherdauer:** Bis zur Abmeldung oder bis die Sitzung endet. Eine Sitzung mit einer Anmeldung über den
  Anmeldedienst endet nach 30 Minuten ohne Aktivität. Eine Sitzung mit einer Anmeldung nur mit deinem DriveThruRPG-API-Key
  endet spätestens nach 12 Stunden.
  Solange die Seite zum Bearbeiten eines Artikels in Core Earth News ungespeicherten Text enthält, sendet sie alle zehn
  Minuten eine Anfrage, damit die Sitzung nicht endet.

* **Daten:** Cookie `TORG_CONSENT` mit deiner Entscheidung über die optionalen Cookies, ohne Kennung deiner Person oder
  deines Browsers\
  **Zweck:** Damit der Dienst deine Entscheidung beachtet und nicht auf jeder Seite neu fragt.
  Jeder Dienst setzt sein eigenes Cookie.
  Wir speichern deine Entscheidung nur in deinem Browser, nicht auf unseren Servern.\
  **Speicherdauer:** Ein Jahr.

* **Daten:** Cookie `TORG_LANG` mit der Sprache, die du ausgewählt hast\
  **Zweck:** Anzeige der Plattform in deiner Sprache.
  Das Cookie entsteht nur, wenn du selbst auf unserer Seite eine Sprache auswählst.\
  **Speicherdauer:** Bis du den Browser schließt; mit deiner Einwilligung länger, siehe unten.

* **Daten:** Liste der letzten Meldungen des Torg Codex, des DCIS und von Core Earth News im Sitzungsspeicher deines
  Browsers (`sessionStorage`), wenn du angemeldet bist: höchstens 20 Einträge je Dienst mit Titel, Text, Uhrzeit und
  gegebenenfalls einem Link, dazu ein Prüfwert, der die Liste deiner Anmeldung zuordnet.
  Der Torg Codex merkt sich dort außerdem die Kennungen der Benachrichtigungen, die er dir schon gezeigt hat.\
  **Zweck:** Damit du Meldungen, zum Beispiel über eine gespeicherte Änderung oder das Laden deiner Bibliothek, über die
  Glocke noch einmal nachlesen kannst.
  Die Liste bleibt in deinem Browser; wir erhalten sie nicht.\
  **Speicherdauer:** Bis du den Browser-Tab schließt, nach der Abmeldung wieder eine Seite des Dienstes öffnest oder sich
  im selben Tab jemand anderes anmeldet.

**Rechtsgrundlage der notwendigen Cookies und Speicher:** § 25 Abs. 2 Nr. 2 TDDDG für das Speichern und Auslesen im
Browser, weil es für den von dir gewünschten Dienst unbedingt erforderlich ist; für die weitere Verarbeitung Art. 6
Abs. 1 lit. b DSGVO.

**Optionale Cookies** setzen wir nur mit deiner Einwilligung.
Ohne sie kannst du die Plattform uneingeschränkt nutzen; du siehst Zeiten dann in UTC, wenn dein Nutzerprofil keine
andere Zeitzone enthält:

* **Daten:** Cookie `TORG_LANG` mit der Sprache, die du ausgewählt hast, über das Ende der Browsersitzung hinaus\
  **Zweck:** Damit die Plattform bei deinem nächsten Besuch in deiner Sprache erscheint.
  Mit deiner Einwilligung merkt sich das Cookie auch die Sprache eines Links mit Sprachangabe, den du öffnest.\
  **Speicherdauer:** Ein Jahr, oder bis du deine Einwilligung widerrufst.

* **Daten:** Cookie `TORG_TZ` des DCIS, des Torg Codex und von Core Earth News, künftig auch von Torgen, mit der
  Zeitzone deines Browsers, zum Beispiel `Europe/Berlin`\
  **Zweck:** Anzeige von Datum und Uhrzeit in deiner Zeitzone und Vorbelegung der Zeitzone, wenn der Dienst ein neues
  Nutzerprofil für dich anlegt.
  Jeder Dienst setzt sein eigenes Cookie.\
  **Speicherdauer:** Ein Jahr, oder bis du deine Einwilligung widerrufst.

**Rechtsgrundlage der optionalen Cookies:** deine Einwilligung nach § 25 Abs. 1 TDDDG und Art. 6 Abs. 1 lit. a DSGVO.
Der Widerruf gilt für die Zukunft (Art. 7 Abs. 3 DSGVO).

### Technische Protokolle und Metriken

Für den sicheren Betrieb protokollieren die Server technische Ereignisse, zum Beispiel Zeitpunkt, aufgerufene
Schnittstelle, Antwortstatus, Bearbeitungsdauer und eine zufällige Trace-Kennung.
Alle Protokollzeilen einer Sitzung tragen dieselbe Korrelationskennung `sessionId`.
Sie ist eine zufällige Kennung, die nicht aus der Sitzungskennung abgeleitet ist und nicht zur Übernahme deiner
Sitzung taugt.
Sie verbindet aber alle Anfragen einer Sitzung und ist deshalb ein pseudonymes Datum.
Nach der Abmeldung erhält die nächste Sitzung eine neue Korrelationskennung.

* Die Protokolle des Torg Codex und des Bots enthalten keine Namen, Benutzernamen, Discord-Nutzerkennungen, API-Keys,
  Zugangstokens und keine Liste deiner Publikationen.
* Die Protokolle des DCIS enthalten bei Änderungen von Daten die ID deines Nutzerprofils, die Kennungen der
  geänderten Datenobjekte und Rollennamen, damit wir Fehler und Missbrauch nachvollziehen können.
  Wenn du nicht angemeldet bist, steht dort „anonymous“.
  Sie enthalten keine Namen, Benutzernamen, E-Mail-Adressen und Discord-IDs.
* Die Protokolle von Core Earth News enthalten bei Änderungen eines Artikels die ID des Nutzerprofils, die Kennung und
  den Zustand des Artikels.
  Bei Anmeldungen und Änderungen eines Nutzerprofils enthalten sie dessen ID und Rollennamen.
  Bei den Daten aus dem DCIS nennen sie nur Art, Kennung und Version des Datenobjekts, bei der Kopie eines Bildes von
  einer anderen Website deren Adresse (Host) und die Größe des Bildes.
  Sie enthalten keine Namen, Benutzernamen, E-Mail-Adressen und keine Texte der Artikel.

Zusätzlich erfassen die Server zusammengefasste Betriebskennzahlen (Metriken), zum Beispiel die Anzahl der Aufrufe
je Seite. Sie enthalten keine personenbezogenen Daten.

**Rechtsgrundlage:** Art. 6 Abs. 1 lit. f DSGVO (Sicherheit, Fehleranalyse und Stabilität des Dienstes).\
**Speicherdauer der Protokolle:** 90 Tage.

## Torg Codex

### Lesen ohne Anmeldung

Ohne Anmeldung kannst du die kostenlosen Inhalte des Torg Codex lesen.
Dabei entstehen nur die Verbindungsdaten und Protokolle, die oben beschrieben sind.

### Anmeldung mit deinem DriveThruRPG-API-Key

Im Web-Reader meldest du dich mit deinem DriveThruRPG-API-Key an.
Programme, die die Lese-Schnittstelle nutzen, senden den Key bei jeder Anfrage mit.
Der Torg Codex übermittelt den Key an DriveThruRPG und erhält dafür ein zeitlich begrenztes Zugangstoken.
Mit diesem Token liest er die Liste deiner gekauften Produkte und ermittelt daraus, welche Publikationen des Torg
Codex für dich freigeschaltet sind.

Dabei entstehen folgende Daten:

* **Daten:** Zugangstoken von DriveThruRPG (ohne API-Key), ein SHA-256-Fingerabdruck deines API-Keys, deine
  DriveThruRPG-Kundennummer und die Liste deiner freigeschalteten Publikationen, gespeichert in deiner Sitzung\
  **Zweck:** Damit der Torg Codex dir die Inhalte zeigt, die du besitzt, ohne dass du dich auf jeder Seite neu
  anmelden musst.\
  **Speicherdauer:** Bis zur Abmeldung oder bis die Sitzung endet, spätestens nach 12 Stunden.

* **Daten:** Die Produkt-Nummern deiner DriveThruRPG-Bibliothek und deine Kundennummer, abgelegt unter dem
  SHA-256-Fingerabdruck deines API-Keys im Arbeitsspeicher. Aus dem Fingerabdruck lässt sich der Key nicht
  zurückrechnen.\
  **Zweck:** Damit die Bibliothek nicht bei jeder Anmeldung neu von DriveThruRPG geladen werden muss. Dieser
  Zwischenspeicher wird mit dem Bot geteilt.\
  **Speicherdauer:** Höchstens 12 Stunden oder bis zu einem Neustart des Dienstes.

* **Daten:** Hinweise zum Stand des Ladens deiner Bibliothek, die der Torg Codex dir im Browser anzeigt\
  **Zweck:** Information über den Fortschritt und über Fehler.
  Die Instanzen des Torg Codex tauschen diese Hinweise untereinander aus, damit sie dich erreichen, egal welche
  Instanz deine nächste Anfrage beantwortet.\
  **Speicherdauer:** Bis du den Hinweis gesehen hast, höchstens eine Stunde.

Dein API-Key selbst wird weder in der Sitzung noch in einem Zwischenspeicher aufbewahrt, nicht auf einen Datenträger
geschrieben, nicht protokolliert und an keine andere Stelle als DriveThruRPG übermittelt.
Wenn du dich nur mit deinem API-Key anmeldest, hast du kein Nutzerprofil, und der Torg Codex speichert über deine
Sitzung und den oben beschriebenen Zwischenspeicher hinaus keine Daten über dich.

**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO.

### Dein Nutzerprofil im Torg Codex

Wenn du dich zum ersten Mal über den Anmeldedienst (siehe unten) beim Torg Codex anmeldest, legt der Torg Codex ein
Nutzerprofil für dich an.
Das gilt für jede Person, die sich so anmeldet, unabhängig davon, ob sie in der Redaktion mitarbeitet.
Das Nutzerprofil enthält:

* die Anmeldekennung (Aussteller und Subject) deines Kontos beim Anmeldedienst und eine interne Kennung (UUID),
* deinen Benutzernamen und deinen Namen, anfangs aus dem Anmeldedienst übernommen,
* deine E-Mail-Adresse aus dem Anmeldedienst, verschlüsselt gespeichert (AES-256 im GCM-Modus),
* deine Discord-ID, wenn du dein Discord-Konto verknüpfst (siehe „Discord-Bot ‚Torg Codex‘“), verschlüsselt
  gespeichert; damit ein Discord-Konto nicht mit zwei Profilen verknüpft wird, speichern wir zusätzlich einen
  schlüsselgebundenen Prüfwert der Discord-ID, aus dem sich die Kennung nicht zurückrechnen lässt,
* deinen DriveThruRPG-API-Key, nur wenn du ihn selbst in deinem Profil hinterlegst, verschlüsselt gespeichert,
* deine Zeitzone, deinen bevorzugten Benachrichtigungskanal (Discord oder E-Mail) und die Einstellung, ob dein
  Profil öffentlich sichtbar ist,
* deine Rollen, die aus den Gruppen deines Kontos beim Anmeldedienst stammen, und den Zeitpunkt der letzten Prüfung
  der Rollen,
* die Zeitpunkte der Erstellung, der letzten Änderung, einer Sperre und des Schließens sowie die Historie des Profils:
  Änderungen der Rollen, Erstellen und Widerrufen von API-Keys, Sperren und Verknüpfungen eines Discord-Kontos.

Dein Profil sehen nur du und Admins.

* **Dein DriveThruRPG-API-Key im Profil:** Wenn du den Key hinterlegst, nutzt der Torg Codex ihn nach jeder Anmeldung
  über den Anmeldedienst, um die Publikationen freizuschalten, die du besitzt, genau wie bei einer Anmeldung mit dem
  Key.
  Dazu übermittelt er den Key an DriveThruRPG.
  Sitzung und Zwischenspeicher enthalten dann nur, was unter „Anmeldung mit deinem DriveThruRPG-API-Key“ beschrieben
  ist, nie den Key selbst.
  Du kannst den Key jederzeit aus deinem Profil löschen; er wird dann aus der Datenbank entfernt.
* **API-Keys deines Profils:** Du kannst API-Keys für Programme anlegen, die die Schnittstelle der Redaktion nutzen.
  Der Torg Codex zeigt einen Key nur einmal, direkt nach dem Anlegen.
  Er speichert nur ein Präfix, das den Key bezeichnet, und einen schlüsselgebundenen Prüfwert des Keys (HMAC-SHA-256),
  nie den Key selbst, dazu die Beschreibung, die Rollen, das Ablaufdatum, den Zeitpunkt der letzten Nutzung und eine
  Begrenzung der Anfragen.
  Aus dem Prüfwert lässt sich der Key nicht zurückrechnen.
  Ein API-Key wird gelöscht, wenn du ihn widerrufst oder dein Profil gelöscht wird.
* **Discord-Verknüpfungscodes:** Zum Verknüpfen deines Discord-Kontos zeigt dein Profil einen Einmalcode.
  Der Torg Codex speichert nur einen schlüsselgebundenen Prüfwert des Codes zusammen mit dem Bezug zu deinem Profil.
  Der Code gilt zehn Minuten; er wird nach seiner Nutzung oder nach seinem Ablauf gelöscht.
* **Keine Passwörter:** Der Torg Codex speichert keine Passwörter; deine Zugangsdaten prüft der Anmeldedienst.
* **Prüfprotokoll der Redaktion:** Wenn du in der Redaktion mitarbeitest, hält ein Prüfprotokoll jede gespeicherte
  redaktionelle Änderung fest: interne Kennung des Handelnden, Art und Kennung des geänderten Eintrags, Zeitpunkt,
  Aktion und Revision.
  Es enthält weder Namen noch Texte.

**Zweck:** Dein Konto im Torg Codex, die Prüfung deiner Rechte, die Freischaltung der Publikationen, die du besitzt,
die Verknüpfung des Bots mit deinem Konto, der Zugang für deine Programme und die Nachvollziehbarkeit der Änderungen am
Katalog.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO; für das Prüfprotokoll und die Historie des Profils zusätzlich
Art. 6 Abs. 1 lit. f DSGVO (unser Interesse an nachvollziehbaren Änderungen und an der Abwehr von Ansprüchen).\
**Speicherdauer:** Solange dein Konto besteht.
Wenn du dein Konto nicht mehr brauchst oder deine Mitarbeit in der Redaktion endet, schließen wir dein Konto; es ist
dann sofort gesperrt.
Drei Jahre nach dem Schließen löschen wir das Profil zusammen mit seinen API-Keys, seiner Historie und seinem
Prüfprotokoll.
Die Löschung unterbleibt, solange ein Rechtsstreit läuft oder zu erwarten ist oder du der Aufbewahrung schriftlich
zugestimmt hast.
Die Inhalte des Katalogs, die du bearbeitet hast, bleiben erhalten, sind danach aber mit keinem Konto mehr verbunden.

## Anmeldung über den Anmeldedienst

Beim DCIS, beim Torg Codex und bei Core Earth News meldest du dich mit einem Nutzerprofil über den Anmeldedienst an,
das IAM-System (Keycloak) von pandur.org. Dort hast du einen registrierten Account.
Der Anmeldedienst speichert dein Konto: deinen Benutzernamen, deinen Namen, deine E-Mail-Adresse, deine Zugangsdaten
und die Gruppen, die deine Rollen festlegen.

Bei der Anmeldung übermittelt der Anmeldedienst dem jeweiligen Dienst in einem signierten Token:

* den Aussteller (die Adresse des Anmeldedienstes) und das Subject (eine dauerhafte Kennung deines Kontos),
* deinen Benutzernamen und deinen Namen,
* deine E-Mail-Adresse,
* deine Gruppen und Rollen.

**Zweck:** Sichere Anmeldung und Prüfung deiner Berechtigungen.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO.\
**Speicherdauer:** Das Konto beim Anmeldedienst besteht, bis es gelöscht wird; du kannst die Löschung jederzeit bei
uns verlangen.
Die Token selbst speichern die Dienste nur in der Sitzung.

## Delphi Council Information System (DCIS)

### Dein Nutzerprofil

Das DCIS legt bei deiner ersten Anmeldung im Web-Interface oder bei deiner ersten Anfrage an seine Schnittstelle ein
Nutzerprofil an.
Es enthält:

* die Anmeldekennung (Aussteller und Subject) und eine interne Kennung (UUID),
* deinen Benutzernamen beim Anmeldedienst,
* deinen Namen, anfangs aus dem Anmeldedienst übernommen; du kannst ihn ändern,
* deine E-Mail-Adresse aus dem Anmeldedienst und, falls hinterlegt, deine Discord-ID; beide speichert das DCIS
  verschlüsselt (AES-256 im GCM-Modus),
* deine Zeitzone, anfangs aus dem Cookie `TORG_TZ` übernommen, und deinen bevorzugten Benachrichtigungskanal (Discord oder
  E-Mail),
* die Einstellung, ob dein Profil öffentlich sichtbar ist; ein neues Profil ist nicht öffentlich sichtbar,
* deine Rollen,
* die API-Keys, die du für Programme anlegst: Das DCIS speichert nur ein Präfix, das den Key bezeichnet, und einen
  schlüsselgebundenen Prüfwert des Keys (HMAC-SHA-256), nie den Key selbst, dazu die Beschreibung, die Rollen, das
  Ablaufdatum, den Zeitpunkt der letzten Nutzung und eine Begrenzung der Anfragen,
* eine Sperrliste mit anderen Nutzerprofilen, die du selbst pflegst,
* Zeitpunkte der Erstellung, der letzten Änderung und einer Deaktivierung sowie die Historie des Profils.

Wer dein Profil sieht:

* Ein aktives, öffentlich sichtbares Profil sehen alle, auch Besucher ohne Anmeldung.
* Du selbst, Judges und Admins sehen und verwalten jedes Profil, auch die Sperrliste.
* Deine E-Mail-Adresse und deine Discord-ID sehen nur du und Admins.
  Aussteller und Subject sehen nur Admins.
* Orgas haben keine Rechte an den Profilen anderer Nutzer.

**Zweck:** Dein Konto im DCIS, die Zuordnung deiner Agenten und Beiträge und die Prüfung deiner Rechte.
Die E-Mail-Adresse und die Discord-ID dienen der Kontaktaufnahme in Fragen deines Kontos und dem Versand der Benachrichtigungen, die im Abschnitt
„Benachrichtigungen“ beschrieben sind.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO.\
**Speicherdauer:** Solange dein Konto besteht; zum Schließen und Löschen siehe unten.

### Rollen und Abgleich mit dem Anmeldedienst

Die Rollen im DCIS sind Führungsoffizier, Commander, Orga, Judge und Admin.
Jedes Profil hat die Rolle Führungsoffizier.
Der Anmeldedienst legt die Rollen fest: Bei jeder Anmeldung übernimmt das DCIS die Rollen aus dem Token.
Fehlt dir die Gruppe `handler`, trägt das DCIS sie bei deiner ersten Anmeldung im Web-Interface beim Anmeldedienst ein.
Nur Admins ändern Rollen; das DCIS schreibt die Änderung zuerst in den Anmeldedienst und dann in dein Profil.
Judges und Admins können die Rollen eines Profils neu aus dem Anmeldedienst laden.
Jede Änderung der Rollen oder des Benutzernamens erzeugt einen Eintrag in der Historie deines Profils.

**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO.

### Nutzung der Schnittstelle

Programme können die Schnittstelle (REST-API) des DCIS mit einem Token des Anmeldedienstes nutzen.
Bei der ersten Anfrage legt das DCIS dein Profil an, spätere Anfragen gleichen es ab wie eine Anmeldung.
Damit nicht jede Anfrage die Datenbank liest, merkt sich das DCIS im Arbeitsspeicher, welches Profil zu welcher
Token-Identität gehört (Aussteller, Subject, Benutzername, Name, E-Mail-Adresse und Rollen).
Dieser Zwischenspeicher fasst höchstens 1024 Einträge, verdrängt den am längsten nicht genutzten Eintrag zuerst und
ist nach einem Neustart leer.

**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO.

### Daten der gemeinsamen Kampagne

Das DCIS führt die gemeinsame Kampagne des Delphi Council.
Jede Fraktion ist ein eigener Mandant: Ihre Daten sind von den Daten der anderen Fraktionen getrennt.
Deine Rollen gelten dagegen für alle Fraktionen.

> **Dein Agent in den Nachrichten?** Das entscheidest du.
> Core Earth News darf einen Agenten nur nennen, wenn sein Führungsoffizier es im DCIS erlaubt hat.
> Die Erlaubnis ist zu Beginn ausgeschaltet, und du kannst sie jederzeit widerrufen.
> Einzelheiten stehen im Abschnitt „Deine Einwilligung: dein Agent in Core Earth News“.

In der Kampagne entstehen folgende Daten, die mit deinem Profil verbunden sein können:

* **Agenten**, die Spielfiguren der Führungsoffiziere: Name, Beschreibung, Beruf, Porträt, Kosmos, Fraktion,
  Erfahrungspunkte und interne Notizen; Eigentümer ist das Profil des Führungsoffiziers.
* **Briefings** einer Mission: Commander, Datum, Ort und Team, also die Anmeldungen der Agenten mit ihrem Status.
* **Debriefs** eines Briefings: Ergebnis, Beschreibung und Ergebnisse der Agenten.
* **Berichte**: Name, Commander, Datum, Bezug zu einer Notiz an Agenten, Ergebnis und Team.
* **Missionen** und **Notizen an Agenten**, die Orgas anlegen; sie enthalten in der Regel keine Daten über dich.
* die **Personalakte** eines Agenten: die Liste seiner Briefings und Berichte; sie fügt keine eigenen Daten hinzu.
* die **Historie** jedes Datenobjekts: Wer hat wann was angelegt, geändert, gelöscht oder wiederhergestellt, und welche
  Einträge haben Nutzer von Hand hinzugefügt.
  Ein Eintrag nennt als Ersteller dein Profil.
* **Porträts**: Ein hochgeladenes Bild speichert die Plattform zusammen mit der
  internen Kennung (UUID) deines Nutzerprofils als Eigentümer.
  Gibst du stattdessen eine externe Adresse an, lädt der Browser jedes Betrachters das Bild von diesem fremden Server;
  dieser erfährt dabei die IP-Adresse des Betrachters.
  Wir senden dabei keine Herkunftsadresse mit; das Hochladen ist der empfohlene Weg.

Wer was sehen kann:

* Die Liste der Agenten und ihre Detailseiten sind öffentlich.
  Die Sitemap des DCIS nennt die Detailseiten aktiver Agenten, sodass Suchmaschinen sie finden und aufnehmen können.
  Agenten im Ruhestand, pseudonymisierte Agenten und die Agenten eines gesperrten oder geschlossenen Kontos nennt sie
  nicht.
  Den Eigentümer eines Agenten sehen nur der Eigentümer selbst, Orgas, Judges und Admins; die internen Notizen sehen nur
  Orgas und Admins.
  Ob du der Nennung in Core Earth News zugestimmt hast, sehen im DCIS nur du, Orgas, Judges und Admins.
* Angemeldete Nutzer sehen die Briefings veröffentlichter Missionen.
  Den Commander eines Briefings sehen nur Orgas, Judges, Admins, der Commander selbst und die
  Führungsoffiziere angemeldeter Agenten.
* Berichte und Debriefs sind nicht öffentlich.
  Sie sehen nur Orgas, Judges, Admins, der Commander und die Führungsoffiziere von Agenten mit bestätigter Anmeldung.
* Einträge der Historie sind öffentlich, privat oder geheim.
  Öffentliche Einträge sieht jeder, der das Datenobjekt sieht.
  Private Einträge sehen Orgas, Judges, Admins, der Ersteller und der Nutzer, dem das Datenobjekt gehört.
  Geheime Einträge sehen nur Orgas, Judges und Admins.
  Den Ersteller eines Eintrags sehen nur Orgas, Judges, Admins, der Nutzer, dem das Datenobjekt gehört, und der
  Ersteller selbst.
* Die interne Notiz einer Notiz an Agenten sehen nur Orgas, Judges und Admins.

**Zweck:** Führung der gemeinsamen Kampagne, die Zusammenarbeit der Teilnehmenden und eine nachvollziehbare
Geschichte der Kampagne.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO; für die Historie zusätzlich Art. 6 Abs. 1 lit. f DSGVO (unser
Interesse und das Interesse der anderen Teilnehmenden an einer nachvollziehbaren und widerspruchsfreien Kampagne).

### Teilnahmebeschränkungen

Das DCIS hält Nutzer auseinander, die keine Spielrunde teilen dürfen.
Die Teilnehmenden eines Briefings oder eines Berichts sind sein Commander und die Führungsoffiziere der Agenten mit
bestätigter Anmeldung.
Eine Anmeldung, ein Hinzufügen, eine Bestätigung und ein neuer Termin eines Briefings werden abgelehnt, wenn das Profil
eines Führungsoffiziers gesperrt oder geschlossen ist, wenn die Sperrliste einer teilnehmenden Person eine andere nennt,
wenn ein Judge zwei Teilnehmende auf die Arbitration-Sperrliste eines laufenden Schiedsverfahrens gesetzt hat oder wenn
der Commander, ein Judge oder ein Admin den Führungsoffizier vom Briefing ausgeschlossen hat.

* Das DCIS speichert einen Ausschluss von einem Briefing mit den Kennungen des Briefings, des ausgeschlossenen
  Führungsoffiziers und des Profils, das ihn ausgeschlossen hat, sowie dem Zeitpunkt; es löscht den Ausschluss mit dem
  Briefing oder dem Profil.
* Die Ablehnung nennt keinen Grund und keinen anderen Nutzer, damit niemand erfährt, wer wen ausgeschlossen hat.
  Die Protokolle enthalten nur die Kennungen des Briefings oder Berichts, des Agenten und des handelnden Profils.
* Wer von einem Briefing ausgeschlossen ist, sehen nur der Commander des Briefings, Judges und Admins; den Namen eines
  ausgeschlossenen Führungsoffiziers sehen sie nur, wenn sie das Profil sehen dürfen.
  Die Historie des Briefings hält jeden Ausschluss in einem privaten Eintrag fest.

**Zweck:** Eine faire Spielrunde ohne Nutzer, die nicht zusammen spielen wollen oder dürfen.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO; Art. 6 Abs. 1 lit. f DSGVO (das Interesse der Teilnehmenden an
einer Spielrunde ohne Konflikte).

### Löschmarkierung

Wenn du im DCIS ein Briefing, einen Debrief, einen Bericht oder ein anderes Datenobjekt außer einem Agenten löschst,
wird es nicht entfernt, sondern als gelöscht markiert.
Ein markiertes Objekt erscheint in keiner Liste, keiner Detailseite und keiner Historie mehr.
Nur Orgas, Judges und Admins können markierte Objekte ausdrücklich anzeigen und wiederherstellen.
Ein Commander kann seine eigenen gelöschten Briefings und Berichte sowie die gelöschten Debriefs seiner Briefings in
einer knappen Liste ohne Team und Texte sehen und wiederherstellen.
Ein deaktiviertes Nutzerprofil sehen nur sein Eigentümer, Judges und Admins.

**Zweck:** Schutz vor versehentlichem Löschen und Erhalt einer widerspruchsfreien Kampagne.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. f DSGVO.\
**Speicherdauer:** Markierte Objekte werden innerhalb von 14 Tagen pseudonymisiert und gelöscht, sobald sie für die
Funktionsfähigkeit und die Konsistenz der Kampagne nicht mehr notwendig sind.
Die Kampagne ist eine Geschichtsschreibung der Spielrunde. Daten, die dafür nötig sind, können deshalb nicht endgültig
gelöscht werden; sie bleiben pseudonymisiert erhalten, ohne Verbindung zu dir.
Bis dahin bleiben markierte Objekte mit Markierung gespeichert.
Du kannst die Löschung von Daten über dich jederzeit verlangen (siehe „Deine Rechte“).

### Pseudonymisierung von Agenten

Das Löschen eines Agenten pseudonymisiert die Daten im Agenten, statt ihn zu entfernen:

* Der Name wird durch ein Pseudonym der Form `pseudonym-<Kennung>` ersetzt.
* Beschreibung und Porträt werden entfernt; ein hochgeladenes Porträt wird gelöscht.
* Der Agent wird in den Ruhestand versetzt.
  Seine übrigen Angaben, zum Beispiel Beruf, Kosmos, Fraktion und Erfahrungspunkte, und seine Historie bleiben erhalten.
* Der Agent bleibt deinem Nutzerprofil zugeordnet.
  Du kannst ihn reaktivieren und ihm einen neuen Namen und eine neue Beschreibung geben.
  Die gelöschten Daten werden dabei nicht wiederhergestellt.
* Deine Einwilligung zur Nennung des Agenten in Core Earth News endet; sie bleibt auch nach einer Reaktivierung
  ausgeschaltet.
* Die Einträge seiner Historie bleiben erhalten.
  Texte, die du dort selbst geschrieben hast, ersetzen wir durch `Removed at the deletion of the operative`; Zeitpunkt
  und Ersteller dieser Einträge bleiben.
  Einträge anderer bleiben unverändert.
  Nennt einer davon noch den alten Namen, entfernen wir diese Angabe auf deinen Wunsch.

Solange die Zuordnung besteht, sind auch die Daten eines gelöschten Agenten personenbezogene Daten über dich.
Die Zuordnung sehen nur du, Orgas, Judges und Admins; alle anderen sehen nur das Pseudonym.
Wenn du auch die Zuordnung entfernen lassen möchtest, lass dein Konto löschen (siehe „Schließen und Löschen deines
Kontos“).

Orgas, Judges und Admins können einen Agenten einem anderen Führungsoffizier zuordnen, auch einen gelöschten.
Du hast dann keine Rechte mehr an ihm.

* Die Historie des Agenten hält die Kennungen (UUID) der Nutzerprofile des bisherigen und des neuen Eigentümers fest.
  Diesen Eintrag sehen nur Orgas, Judges, Admins und der jeweilige Eigentümer.
* Der neue Eigentümer sieht die öffentlichen Einträge aus der Zeit davor, aber weder die privaten Einträge noch, wer die
  Einträge geschrieben hat; ausgenommen sind Einträge, die er selbst geschrieben hat.
  Von den privaten Einträgen sieht er außerdem die über Beginn und Ende der Einwilligungen, ohne ihren Ersteller.
* Du siehst nach der Zuordnung nur noch die öffentlichen Einträge und die privaten Einträge, die du geschrieben hast.
* Die Historien beider Nutzerprofile erhalten einen Eintrag mit der Kennung des Agenten.
* Ein Porträt, das du hochgeladen hast, gehört danach dem neuen Eigentümer.
* Deine Einwilligung zur Nennung des Agenten in Core Earth News endet.
  Der neue Eigentümer entscheidet selbst neu.

Briefings und Berichte nennen einen Agenten nur mit seiner Kennung.
Nach der Pseudonymisierung erscheint dort und in der Personalakte das Pseudonym.
Agenten im Ruhestand bleiben für alle lesbar, weil Spieler die Agenten ihrer Kampagne nachschlagen; ein gelöschter Agent
zeigt dabei nur sein Pseudonym und die übrigen Angaben.

**Zweck:** Entfernung von Name, Beschreibung und Porträt auf deinen Wunsch bei Erhalt einer widerspruchsfreien Kampagne;
bei der Zuordnung zu einem anderen Führungsoffizier die Fortführung des Agenten und die Nachvollziehbarkeit des
Wechsels.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. f DSGVO.\
**Speicherdauer:** Die Zuordnung bleibt, bis der Agent jemand anderem zugeordnet oder dein Konto gelöscht wird.
Die Kennungen früherer Eigentümer in der Historie bleiben ohne feste Frist erhalten; nach der Löschung des Kontos führen
sie zu keinem Nutzerprofil mehr.

### Schließen und Löschen deines Kontos

**Schließen:** Du kannst dein Nutzerprofil jederzeit selbst deaktivieren; das ist das Schließen deines Kontos.
Es ist dann sofort gesperrt: Nur du, Judges und Admins sehen es noch.
Deine Rollen und deine Beiträge bleiben dabei unverändert, und du kannst das Profil wiederherstellen.
Deine Einwilligungen zur Nennung deiner Agenten in Core Earth News enden mit dem Schließen, und sie bleiben
ausgeschaltet, wenn das Konto wieder geöffnet wird.
Bereits veröffentlichte Artikel bleiben bestehen.

**Löschen:** Drei Jahre nach dem Schließen löscht ein täglicher Vorgang das Profil und seine personenbezogenen Daten
automatisch.
Die Löschung unterbleibt, solange ein Rechtsstreit läuft oder zu erwarten ist oder du der Aufbewahrung schriftlich
zugestimmt hast.
Du kannst die Löschung deines Kontos jederzeit bei uns verlangen.

Bei der Löschung deines Kontos

* löschen wir dein Nutzerprofil: deinen Namen, deinen Benutzernamen, deine Anmeldekennung, deine E-Mail-Adresse, deine
  Discord-ID, deine Einstellungen, deine API-Keys, deine Sperrliste und die Historie des Profils,
* entfernen wir die Verbindung deiner Agenten, Briefings, Debriefs, Berichte und Historieneinträge zu deinem
  Profil; diese Beiträge gehören danach der Organisation der Kampagne, und dein Name erscheint nicht mehr bei ihnen,
* pseudonymisieren wir alle deine Agenten, auch bereits gelöschte, und entfernen ihre Zuordnung zu dir,
* löschen wir die Porträts deiner Agenten, die du hochgeladen hast, sofern kein anderes Datenobjekt sie nutzt.
  Ein Porträt, das mit einem Agenten an einen anderen Führungsoffizier übergegangen ist, bleibt bei diesem Agenten,
* behalten wir alle anderen Bilder, die du hochgeladen hast, zum Beispiel Titelbilder von Missionen und Berichten; wir
  entfernen aber die Kennung deines Profils von ihnen, sodass sie keinen Eigentümer mehr haben,
* verlieren die Historieneinträge, die du geschrieben hast, ihren Ersteller und erhalten den Text
  `Removed by pseudonymization`, auch bei Agenten, die inzwischen jemand anderem gehören.
  Einträge über Beginn und Ende einer Einwilligung verlieren nur ihren Ersteller; ihr Text enthält keine Daten über dich.

**Eine Ausnahme:** Wenn du für einen Agenten in die Nennung in Core Earth News eingewilligt hast, bleibt der Nachweis
darüber drei Jahre über die Löschung hinaus gespeichert, gerechnet bis zum Jahresende (siehe „Nachweis deiner
Einwilligung“).

Die übrigen Inhalte der Kampagne bleiben erhalten: die Teilnahme von Agenten an Missionen, Briefings, Debriefs,
Berichte, Ergebnisse und Historie.
Ohne sie würden die Geschichte der Kampagne und die Beiträge der anderen Teilnehmenden lückenhaft und widersprüchlich.
Nach der Löschung sind diese Inhalte mit keinem Konto mehr verbunden.
Wenn ein Freitext, den du geschrieben hast, deinen Namen oder andere Daten über dich enthält, entfernen wir diese
Angaben auf deinen Wunsch.
Wenn du Name, Beschreibung und Porträt deiner Agenten schon früher entfernen möchtest, lösche die Agenten vor dem
Schließen deines Kontos; ihre Zuordnung zu dir endet erst mit der Löschung des Kontos.
Die Nutzungsbedingungen regeln die Rechte an deinen Beiträgen.

**Rechtsgrundlage:** Für das Aufbewahren der Inhalte der Kampagne Art. 6 Abs. 1 lit. f DSGVO.
Unser berechtigtes Interesse und das der anderen Teilnehmenden liegt in einer vollständigen und widerspruchsfreien
gemeinsamen Kampagne.
Für das Aufbewahren wegen eines Rechtsstreits Art. 17 Abs. 3 lit. e DSGVO.

## Core Earth News (CEN)

### Deine Einwilligung: dein Agent in Core Earth News

> **Kurz gesagt:** Core Earth News darf deinen Agenten nur nennen, wenn du es erlaubst.
> Ohne deine Erlaubnis veröffentlicht es keinen Artikel über ihn.
> Du kannst sie jederzeit widerrufen.
> Artikel, die bis dahin veröffentlicht sind, bleiben bestehen.

**Was du erlaubst:** Core Earth News darf deinen Agenten in allen Artikeln über die Kampagne nennen, zum Beispiel in einem
Artikel über ihn, über eine Mission, über einen Bericht oder über eine Notiz an Agenten.
Alle Leser sehen die veröffentlichten Artikel, auch ohne Konto.
Core Earth News darf diese Artikel vollständig auf seiner Webseite und auf Discord veröffentlichen.
Torganized Play kann Artikel auf Discord nur ändern oder zurückziehen, solange es Zugriff auf die Kanäle hat.
Ob dieser Zugriff besteht, liegt außerhalb des Einflusses von Torganized Play.
Die Einwilligung gilt für alle Artikel, die veröffentlicht werden, solange sie besteht.

**Wie du einwilligst:**

* Du schaltest die Einwilligung im DCIS auf der Seite deines Agenten ein, für jeden Agenten einzeln.
  Bei jedem Agenten ist sie zu Beginn ausgeschaltet, auch bei Agenten, die es schon länger gibt.
* Dabei bestätigst du die Erklärung, die unten steht.
  Du versicherst darin, dass du alle nötigen Rechte an Texten, Bildern und Daten anderer Personen hast, und erklärst,
  dass du mindestens 16 Jahre alt bist.
  Ohne diese Erklärung gibt es keine Einwilligung.
* Nur du als Führungsoffizier des Agenten kannst einwilligen.
  Niemand kann das für dich tun, auch kein Admin.
* Die Einwilligung ist freiwillig.
  Sie umfasst immer die Webseite und Discord; eine Einwilligung nur für die Webseite gibt es nicht.
  Wenn du nicht möchtest, dass Discord die Daten deines Agenten erhält, erteile sie nicht.

**Wie du widerrufst:**

* Du schaltest die Einwilligung im DCIS wieder aus, jederzeit und ohne Grund.
  Du kannst uns auch an info@paladins-inn.de schreiben; dann schaltet ein Admin sie auf deinen Wunsch aus.
* Der Widerruf gilt für die Zukunft (Art. 7 Abs. 3 DSGVO).
  Die Verarbeitung bis zum Widerruf bleibt rechtmäßig.
* Core Earth News löscht den Entwurf über deinen Agenten, wenn ihn noch niemand bearbeitet hat.
  Einen bearbeiteten Artikel über ihn oder mit einem Link auf ihn kann die Redaktion ohne deine Einwilligung nicht mehr
  veröffentlichen.
* **Veröffentlichte Artikel bleiben bestehen.**
  Die Redaktion erhält einen Hinweis und kann sie ändern oder zurückziehen.

**Wann die Einwilligung von selbst endet:** wenn dein Agent einem anderen Führungsoffizier zugeordnet wird, wenn du oder ein
Berechtigter ihn löscht und wenn dein Konto geschlossen oder gelöscht wird.
Auch nach einer Reaktivierung des Agenten oder deines Kontos ist sie ausgeschaltet.
Das Versetzen in den Ruhestand beendet sie nicht.

**Was Core Earth News nicht erkennt:** Einen Namen, den ein Redakteur ohne Link in einen Text schreibt, erkennt Core Earth
News nicht.
Die [Nutzungsbedingungen](/articles/terms-of-service) verpflichten die Redakteure, deinen Agenten auch dann nur mit deiner
Einwilligung zu nennen.
Schreib uns, wenn das nicht geschieht.

**Zweck:** Nennung deines Agenten in den Berichten über die gemeinsame Kampagne.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. a DSGVO (deine Einwilligung).\
**Speicherdauer:** Die Einwilligung gilt, bis sie endet; veröffentlichte Artikel bleiben ohne feste Frist erhalten.

#### Wortlaut der Erklärung

Version 2026-12-31.
Das DCIS zeigt dir die Erklärung in deiner Sprache; alle Fassungen haben denselben Inhalt.
Wenn wir den Text ändern, erhält er eine neue Version.
Deine Einwilligung behält dann die Version und den Inhalt, den du bestätigt hast.
Eine Einwilligung in die Version 2026-12-28 gilt für ihren Inhalt weiter, umfasst aber nicht die Veröffentlichung auf Discord.
Eine Einwilligung in die Version 2026-12-28 oder 2026-12-29 gilt für die Nennung weiter, auch für die Kopien an die anderen
Systeme von Torganized Play, umfasst aber nicht die Verarbeitung durch den KI-Dienst von Anthropic.

Deutsch:

> Ich willige ein, dass Core Earth News meinen Agenten in seinen Artikeln über die Kampagne nennt: mit Name,
> Beschreibung, Fraktion und Erfahrungspunkten und mit einem Link auf seine Seite im DCIS.
> Das gilt für alle Artikel, die veröffentlicht werden, solange diese Einwilligung besteht, gleich wovon sie handeln.
> Alle Menschen können diese Artikel im Internet lesen.
> Core Earth News darf diese Artikel vollständig auf seiner Webseite und auf Discord veröffentlichen und sie vollständig an
> die anderen Systeme von Torganized Play senden.
> Torganized Play kann Artikel auf Discord nur ändern oder zurückziehen, solange es Zugriff auf die Kanäle hat.
> Ob dieser Zugriff besteht, liegt außerhalb des Einflusses von Torganized Play.
> Core Earth News darf außerdem die Debriefs und Reports, an denen mein Agent teilnimmt, mit ihren Texten und der
> Bewertung meines Agenten an Anthropic PBC in den USA senden, deren KI der Redaktion hilft, Artikel zu schreiben und zu
> übersetzen.
> Ein Redakteur prüft jeden solchen Text, bevor er veröffentlicht wird.
>
> Ich versichere, dass ich alle nötigen Rechte an den Texten und Bildern des Agenten habe.
> Ich versichere auch, dass ich die Daten anderer Personen, die er enthält, dafür verwenden darf.
> Ich bin mindestens 16 Jahre alt.
>
> Ich kann diese Einwilligung jederzeit im DCIS für die Zukunft widerrufen.
> Artikel, die bis dahin veröffentlicht oder gesendet sind, bleiben bestehen.
>
> Das DCIS speichert als Nachweis die Zeitpunkte, die Version und die Sprache dieser Erklärung, die Kennungen meines
> Profils und des Agenten, meinen Namen und meine E-Mail-Adresse.

Englisch:

<blockquote lang="en">
<p>I consent to Core Earth News naming my operative in its articles about the campaign: with name, description,
faction, and experience points, and with a link to its page in the DCIS.
This applies to all articles that are published while this consent exists, whatever they are about.
Everybody can read these articles on the internet.
Core Earth News may publish these articles in full on its website and on Discord, and it may send them in full to the
other systems of Torganized Play.
Torganized Play can change or withdraw articles on Discord only as long as it has access to the channels.
Whether this access exists is outside the influence of Torganized Play.
Core Earth News may also send the debriefs and reports in which my operative takes part, with their texts and the
assessment of my operative, to Anthropic PBC in the USA, whose AI helps the editors to write and translate articles.
An editor checks every such text before it is published.</p>
<p>I warrant that I hold all necessary rights to the texts and images of the operative.
I also warrant that I may use the data of other persons that it contains for this purpose.
I am at least 16 years old.</p>
<p>I can withdraw this consent in the DCIS at any time with effect for the future.
Articles that are published or sent by then remain.</p>
<p>As evidence, the DCIS stores the times, the version and the language of this declaration, the IDs of my profile and
of the operative, my name, and my email address.</p>
</blockquote>

Französisch:

<blockquote lang="fr">
<p>J’accepte que Core Earth News nomme mon agent dans ses articles sur la campagne : avec son nom, sa
description, sa faction et ses points d’expérience, et avec un lien vers sa page dans le DCIS.
Cela vaut pour tous les articles publiés tant que ce consentement existe, quel que soit leur sujet.
Tout le monde peut lire ces articles sur Internet.
Core Earth News peut publier ces articles dans leur intégralité sur son site web et sur Discord, et les envoyer dans
leur intégralité aux autres systèmes de Torganized Play.
Torganized Play ne peut modifier ou retirer des articles sur Discord que tant qu’il a accès aux salons.
L’existence de cet accès échappe à l’influence de Torganized Play.
Core Earth News peut aussi envoyer les debriefings et les rapports auxquels mon agent participe, avec leurs textes et
l’évaluation de mon agent, à Anthropic PBC aux États-Unis, dont l’IA aide la rédaction à écrire et à traduire des
articles.
Un rédacteur vérifie chacun de ces textes avant sa publication.</p>
<p>Je garantis que je possède tous les droits nécessaires sur les textes et les images de l’agent.
Je garantis aussi que je peux utiliser à cette fin les données d’autres personnes qu’il contient.
J’ai au moins 16 ans.</p>
<p>Je peux retirer ce consentement à tout moment dans le DCIS, avec effet pour l’avenir.
Les articles publiés ou envoyés jusque-là restent.</p>
<p>Comme preuve, le DCIS enregistre les dates et heures, la version et la langue de cette déclaration, les identifiants
de mon profil et de l’agent, mon nom et mon adresse e-mail.</p>
</blockquote>

Spanisch:

<blockquote lang="es">
<p>Consiento que Core Earth News nombre a mi operativo en sus artículos sobre la campaña: con su nombre, su
descripción, su facción y sus puntos de experiencia, y con un enlace a su página en el DCIS.
Esto se aplica a todos los artículos que se publiquen mientras exista este consentimiento, sea cual sea su tema.
Cualquier persona puede leer estos artículos en Internet.
Core Earth News puede publicar estos artículos íntegramente en su sitio web y en Discord, y enviarlos íntegramente a
los demás sistemas de Torganized Play.
Torganized Play solo puede modificar o retirar artículos en Discord mientras tenga acceso a los canales.
Que este acceso exista o no queda fuera de la influencia de Torganized Play.
Core Earth News también puede enviar los debriefs y los informes en los que participa mi operativo, con sus textos y la
valoración de mi operativo, a Anthropic PBC en los Estados Unidos, cuya IA ayuda a la redacción a escribir y traducir
artículos.
Un redactor revisa cada uno de estos textos antes de su publicación.</p>
<p>Garantizo que tengo todos los derechos necesarios sobre los textos y las imágenes del operativo.
Garantizo también que puedo usar para ello los datos de otras personas que contiene.
Tengo al menos 16 años.</p>
<p>Puedo retirar este consentimiento en el DCIS en cualquier momento con efecto para el futuro.
Los artículos publicados o enviados hasta entonces se mantienen.</p>
<p>Como prueba, el DCIS guarda las fechas y horas, la versión y el idioma de esta declaración, los identificadores de mi
perfil y del operativo, mi nombre y mi dirección de correo electrónico.</p>
</blockquote>

#### Nachweis deiner Einwilligung

Beginn und Ende jeder Einwilligung stehen in der Historie des Agenten.
Diese Einträge sehen nur Orgas, Judges, Admins, der jeweilige Führungsoffizier des Agenten und der Ersteller des Eintrags;
nach einer Zuordnung sieht der neue Führungsoffizier auch die älteren dieser Einträge, aber nicht, wer sie erstellt hat.

Zusätzlich speichert das DCIS zu jeder Einwilligung einen Nachweis: die Zeitpunkte von Beginn und Ende, die internen
Kennungen (UUID) deines Nutzerprofils und des Agenten, die Version und die Sprache der Erklärung sowie deinen Namen und
deine E-Mail-Adresse zum Zeitpunkt der Einwilligung.
Die E-Mail-Adresse ist verschlüsselt gespeichert.
Hat dein Nutzerprofil keine E-Mail-Adresse, kannst du trotzdem einwilligen; der Nachweis enthält dann keine.
Den Nachweis sehen nur Admins.

**Der Nachweis bleibt auch dann erhalten, wenn dein Nutzerprofil gelöscht wird.**
Alle anderen Daten deines Profils löschen wir wie beschrieben.
Wenn du nie eingewilligt hast, gibt es keinen Nachweis.

**Zweck:** Klärung, wer die Nennung eines Agenten wann erlaubt hat, zum Beispiel bei Streit oder Missbrauch.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. f DSGVO.
Unser berechtigtes Interesse ist der sichere Betrieb des Dienstes.
Außerdem müssen wir eine Einwilligung nachweisen können (Art. 7 Abs. 1 DSGVO).\
**Speicherdauer:** Drei Jahre nach der Löschung deines Nutzerprofils, gerechnet bis zum Ende des Kalenderjahres; danach
löscht das DCIS den Nachweis automatisch.
Beispiel: Wird dein Profil am 15. März 2030 gelöscht, bleibt der Nachweis bis zum 31. Dezember 2033 gespeichert.
Bei einem Rechtsstreit kann ein Admin die Löschung eines Nachweises sperren, bis er die Sperre aufhebt.

### Lesen ohne Anmeldung

Alle Seiten für Leser sind ohne Konto und ohne Anmeldung zugänglich.
Dabei entstehen nur die Verbindungsdaten, die Cookies für Sprache und Zeitzone und die Protokolle, die oben beschrieben
sind.
Ein Konto brauchen nur die Redaktion und die Administratoren.

### Dein Nutzerprofil in Core Earth News

Wenn du dich zum ersten Mal über den Anmeldedienst bei Core Earth News anmeldest, legt Core Earth News ein Nutzerprofil
für dich an.
Das gilt für jede Person, die sich so anmeldet, auch wenn sie keine Rolle in der Redaktion oder in der Verwaltung hat.
Das Nutzerprofil enthält:

* die Anmeldekennung (Aussteller und Subject) deines Kontos beim Anmeldedienst und eine interne Kennung (UUID),
* deinen Benutzernamen und deinen Namen, anfangs aus dem Anmeldedienst übernommen; deinen Namen kannst du ändern,
* deine E-Mail-Adresse aus dem Anmeldedienst, verschlüsselt gespeichert (AES-256 im GCM-Modus),
* deine Zeitzone, anfangs aus dem Cookie `TORG_TZ` übernommen,
* deine Rollen, die aus den Gruppen deines Kontos beim Anmeldedienst stammen: Administrator, Redakteur aller Fraktionen
  oder Redakteur einer Fraktion, und den Zeitpunkt der letzten Prüfung der Rollen,
* die Zeitpunkte der Erstellung, der letzten Änderung, einer Sperre und des Schließens sowie die Historie des Profils
  mit den Änderungen der Rollen und des Benutzernamens.

Auf deiner Profilseite siehst und änderst du deine Daten und kannst dein Konto schließen.
Dein Profil sehen nur du und Administratoren.
Core Earth News legt keine API-Keys an, speichert keine Discord-ID und keinen DriveThruRPG-API-Key und versendet keine
Benachrichtigungen.

Diese weiteren Daten sind mit dir verbunden:

* **Bilder:** Zu jedem Bild, das du hochlädst oder von einer anderen Website kopieren lässt, speichert Core Earth News
  die interne Kennung (UUID) deines Nutzerprofils als Eigentümer.
  Leser sehen sie nicht.
* **Systeminformationen:** Eine Systeminformation speichert den Namen des Administrators, der sie zuletzt geschrieben
  hat.
  Den Namen sehen nur Administratoren.
  <!-- CEN begin (ADR-071, AI assistance and authors; moves to the legal texts of CEN, package 7b) -->
* **Artikel:** Ein Artikel speichert seine Verfasser: die interne Kennung (UUID) deines Nutzerprofils und deinen Namen,
  wenn du als Redakteur eine Änderung an ihm gespeichert hast. Leser eines veröffentlichten Artikels sehen die Namen
  seiner Verfasser, und die Kopien der veröffentlichten Artikel an die anderen Systeme von Torganized Play enthalten sie,
  aber nie die Kennung deines Profils.
  <!-- CEN end -->

**Zweck:** Dein Konto in Core Earth News und die Prüfung deiner Rechte in Redaktion und Verwaltung.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO.\
**Speicherdauer:** Solange dein Konto besteht.
Nach dem Schließen ist dein Konto sofort gesperrt.
Drei Jahre nach dem Schließen löscht ein täglicher Vorgang das Profil zusammen mit seiner Historie.
Die Löschung unterbleibt, solange ein Rechtsstreit läuft oder zu erwarten ist oder du der Aufbewahrung schriftlich
zugestimmt hast.
Vor der Löschung des Profils ersetzt Core Earth News die Kennung deines Profils bei den Bildern durch `[deleted]`.
Die Bilder und die Artikel bleiben erhalten.
<!-- CEN begin (ADR-071, AI assistance and authors; moves to the legal texts of CEN, package 7b) -->
Auch dein Name als Verfasser eines Artikels bleibt beim Artikel; nur die Kennung deines Profils wird daraus entfernt.
Ein Verfassername ist Teil des veröffentlichten Werks, deshalb behält Core Earth News ihn ohne feste Frist (Art. 6 Abs. 1
lit. f DSGVO: unser Interesse und das der Leser an der Nennung der Verfasser der Berichte; Art. 17 Abs. 3 lit. a DSGVO).
Du kannst dem widersprechen (siehe „Deine Rechte“).
<!-- CEN end -->
Auch der Name in einer Systeminformation bleibt erhalten.

### Daten aus dem DCIS

Core Earth News erhält vom DCIS automatisch Nachrichten über neue, geänderte und gelöschte Notizen an Agenten,
Missionen, Entscheidungspunkte, Berichte, Briefings und Agenten und speichert davon eine Kopie.
Die Kopie enthält nur die Angaben, die ein Artikel verwenden darf:

* von allen Datenobjekten: Kennung, Fraktionen und Zeitpunkte,
* soweit vorhanden: Name, Beschreibung, Ergebnis eines Berichts und die Adresse oder Kennung des Bildes im DCIS,
* von **Agenten mit deiner Einwilligung**: Name, Beschreibung, Erfahrungspunkte, Fraktion und die Adresse des Porträts,
* von **Agenten ohne deine Einwilligung**: nur Kennung, Fraktion, Zeitpunkte und die technischen Angaben, dass die
  Einwilligung fehlt und ob der Agent pseudonymisiert ist.

<!-- CEN begin (ADR-071, AI assistance and authors; moves to the legal texts of CEN, package 7b) -->
Core Earth News erhält auch die Debriefs der Briefings. Von einem Debrief enthält die Kopie den Namen der Mission, die
Beschreibung und das Ergebnis. Von den bestätigten Mitgliedern des Teams eines Debriefs oder Berichts enthält sie die
Kennung des Agenten, das persönliche Debrief und das persönliche Ergebnis, aber **nur für Agenten mit deiner
Einwilligung**; ohne sie wird zu dem Agenten nichts gespeichert, und das Ende der Einwilligung löscht diese Einträge.

Core Earth News übernimmt nicht, wem ein Agent gehört, und auch keine Commander, Anmeldungen, Orte und internen Notizen.
<!-- CEN end -->

Aus den Kopien entstehen Entwürfe für Artikel.
Die Redaktion einer Fraktion wählt aus, was erscheint, und schreibt die Artikel.
Leser sehen nur veröffentlichte Artikel und in der Laufzeile die Namen von Notizen an Agenten, Missionen und
Entscheidungspunkten, die das DCIS öffentlich zeigt.
Wenn du eingewilligt hast, kann ein veröffentlichter Artikel den Namen, die Beschreibung und die Erfahrungspunkte deines
Agenten nennen.
Entwürfe und Kopien sehen nur Redakteure.
Bei der Suche nach einem Link sehen Redakteure die Namen der Datenobjekte ihrer Fraktionen und der öffentlichen
Datenobjekte aller Fraktionen, Agenten aber nur mit Einwilligung.

Wenn du deinen Agenten im DCIS löschst (siehe „Pseudonymisierung von Agenten“), entfernt Core Earth News Name,
Beschreibung, Erfahrungspunkte und Porträtadresse aus seiner Kopie.
Die Kopie enthält danach gar keinen Namen mehr, auch nicht das Pseudonym.
Einen Entwurf, den noch niemand bearbeitet hat, löscht Core Earth News.
Bearbeitete, veröffentlichte und zurückgezogene Artikel ändert Core Earth News nicht selbst: Die Redaktion erhält den
Hinweis, dass die Daten einer Person entfernt wurden, und prüft den Text.
Wenn ein Artikel weiterhin Daten über dich enthält, kannst du die Löschung dieser Daten verlangen (siehe „Deine
Rechte“).

**Zweck:** Berichte über die gemeinsame Kampagne.\
**Rechtsgrundlage für Agenten:** Art. 6 Abs. 1 lit. a DSGVO (deine Einwilligung, siehe „Deine Einwilligung: dein Agent in
Core Earth News“).
Dass Core Earth News das Fehlen einer Einwilligung speichert, beruht auf Art. 6 Abs. 1 lit. f DSGVO: Nur so kann es deine
Entscheidung beachten.\
**Rechtsgrundlage für alle anderen Beiträge** (Missionen, Berichte, Notizen an Agenten, Entscheidungspunkte und
Briefings): Art. 6 Abs. 1 lit. b DSGVO in Verbindung mit dem Nutzungsrecht nach § 6 der
[Nutzungsbedingungen](/articles/terms-of-service), im Übrigen Art. 6 Abs. 1 lit. f DSGVO.
Unser berechtigtes Interesse und das der anderen Teilnehmenden liegt darin, über die gemeinsame Kampagne zu berichten.
Gegen eine Verarbeitung nach lit. f kannst du Widerspruch einlegen (siehe „Deine Rechte“).\
**Speicherdauer:** Ein Entwurf, den niemand bearbeitet, wird 30 Tage nach seiner letzten Änderung gelöscht; Entwürfe zu
Entscheidungspunkten bleiben ohne feste Frist erhalten.
Eine Kopie ohne Artikel wird 90 Tage nach der letzten Nachricht des DCIS gelöscht.
Die Kopie eines Agenten bleibt jedoch, solange ein Artikel auf ihn verlinkt oder die Einwilligung für ihn besteht.
Bearbeitete, veröffentlichte und zurückgezogene Artikel bleiben mit ihrer Kopie ohne feste Frist erhalten.
Endet deine Einwilligung für einen Agenten, werden der unbearbeitete Entwurf über ihn und seine Angaben in der Kopie
gelöscht, sobald Core Earth News die Nachricht des DCIS verarbeitet.

<!-- CEN begin (ADR-071, AI assistance and authors; moves to the legal texts of CEN, package 7b) -->
### Schreiben und Übersetzen mit KI

Redakteure können einen KI-Dienst aus der Kopie eines Datenobjekts des DCIS einen englischen Artikel schreiben oder einen
Text eines Artikels in eine andere Sprache übersetzen lassen.
Den KI-Dienst stellt **Anthropic, PBC** (548 Market Street, PMB 90375, San Francisco, CA 94104, USA) bereit.
Nur ein Knopf eines Redakteurs startet eine Anfrage; Core Earth News sendet nie von sich aus Daten.

* **Was an Anthropic geht:** zum Schreiben die Felder der Kopie, die ein Artikel verwenden darf: Art, Fraktion, Name,
  Beschreibung, Ergebnis, Core Earth Date und Datum des Spiels; bei einem Debrief oder Bericht auch die persönlichen
  Debriefs und Ergebnisse der bestätigten Mitglieder des Teams; bei einem Agenten seine Beschreibung und seine
  Erfahrungspunkte. Zum Übersetzen den Text des zu übersetzenden Felds, auch einen ungespeicherten.
* **Agenten:** Daten eines Agenten gehen nur mit deiner Einwilligung in die Fassung `2026-12-31` oder eine spätere
  Fassung der Erklärung an Anthropic (siehe „Wortlaut der Erklärung“). Eine frühere Einwilligung umfasst nur die Nennung.
  Agenten erscheinen in der Anfrage nur als Platzhalter wie `{{op1}}`, nie mit ihrem Namen oder dem Link auf ihre Seite;
  die Antwort erhält die Links auf unserem Server zurück.
* **Freitext:** Eine Beschreibung oder ein Debrief kann in seinem Freitext Personen nennen. Core Earth News kann solche
  Namen nicht erkennen. Der Redakteur sieht vorher, welche Daten an Anthropic gehen.
* **Was nicht an Anthropic geht:** Nutzerprofile, Kontaktdaten, Zugangsdaten und die Namen der Redakteure.
* **Ergebnis:** Die Antwort ist ein Vorschlag im Formular des Redakteurs. Nur ein Redakteur speichert und veröffentlicht
  ihn. Ein Artikel mit Text, der mit KI geschrieben wurde, zeigt das EU-Symbol für KI-generierte Inhalte, außer ein
  Redakteur, der den Text geprüft hat, hat die Kennzeichnung abgeschaltet.
* **Protokolle und Metriken:** Core Earth News protokolliert keine Anfrage und keine Antwort. Es zählt die Anfragen, ihre
  Dauer und die Tokens, ohne Inhalte.

**Zweck:** Unterstützung der Redaktion beim Schreiben und Übersetzen der Berichte über die gemeinsame Kampagne.\
**Rechtsgrundlage:** für Daten von Agenten Art. 6 Abs. 1 lit. a DSGVO (deine Einwilligung); für die übrigen Beiträge und
die Texte der Redakteure Art. 6 Abs. 1 lit. f DSGVO (unser Interesse an Berichten in vier Sprachen mit wenig Aufwand).\
**Empfänger und Übermittlung:** Anthropic verarbeitet die Daten in den USA als unser Auftragsverarbeiter nach Art. 28
DSGVO. Die Übermittlung stützt sich auf das EU-US Data Privacy Framework (Art. 45 DSGVO), wenn Anthropic zertifiziert ist,
sonst auf die Standardvertragsklauseln der Europäischen Kommission (Art. 46 Abs. 2 lit. c DSGVO).\
**Speicherdauer:** Core Earth News speichert keine Anfrage und keine Antwort. Anthropic bewahrt sie nur so lange auf, wie
seine Bedingungen für die API es nennen, höchstens 30 Tage, sofern das Gesetz nicht länger verlangt.
<!-- CEN end -->

### Bilder von anderen Websites

Redakteure können ein Bild von einer anderen Website übernehmen.
Unser Server lädt das Bild dafür einmal herunter und speichert eine Kopie.
Die andere Website erfährt dabei die IP-Adresse unseres Servers, nicht die des Redakteurs.
Leser erhalten das Bild von unserem Server; ihr Browser ruft die andere Website dafür nicht auf.

**Zweck:** Bebilderung der Artikel über die gemeinsame Kampagne.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO, soweit wir dir als Redakteur diese Funktion nach den
[Nutzungsbedingungen](/articles/terms-of-service) bereitstellen; für Daten anderer Personen auf einem Bild Art. 6 Abs. 1
lit. f DSGVO (unser Interesse an bebilderten Berichten).
Nach § 5 der Nutzungsbedingungen ist der Redakteur dafür verantwortlich, dass er ein Bild und die Daten darauf
veröffentlichen darf.\
**Widerspruch:** Wenn ein Bild dich zeigt oder deine Rechte verletzt, schreib uns an die Adresse im Abschnitt
„Verantwortlicher“; wir prüfen es und entfernen es, wenn es nicht veröffentlicht werden darf.
Die Bilder eines Artikels, den du bearbeiten darfst, kannst du selbst löschen.\
**Speicherdauer:** Solange der Artikel das Bild enthält.

## Discord-Bot „Torg Codex“

Dieser Abschnitt gilt für den Bot.
Der Bot hat **keine eigene Datenbank** für Discord-Nutzer.
Alles, was zu deiner Anmeldung mit `/codex register` gehört, liegt nur im Arbeitsspeicher des Servers und verschwindet
spätestens nach 12 Stunden, bei `/codex logout` oder bei einem Neustart des Dienstes.
Nur wenn du dein Discord-Konto mit deinem Nutzerprofil im Torg Codex verknüpfst, wird deine Discord-ID verschlüsselt in
deinem Profil gespeichert (siehe „Verknüpfung mit deinem Nutzerprofil“).
Deine Discord-Nutzerkennung, dein API-Key und deine DriveThruRPG-Zugangstokens erscheinen *weder in Protokollen noch in
Metriken*.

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

* **Daten:** Zuordnung deiner Discord-Nutzerkennung zu deinem DriveThruRPG-Zugangstoken (ohne API-Key), deiner
  DriveThruRPG-Kundennummer und der Liste deiner freigeschalteten Publikationen\
  **Zweck:** Damit der Bot dir die Inhalte zeigt, die du besitzt, ohne dass du dich bei jedem Befehl neu anmelden
  musst.\
  **Speicherdauer:** Höchstens 12 Stunden; sofort gelöscht bei `/codex logout` oder einem Neustart des Dienstes.

* **Daten:** Die Produkt-Nummern deiner DriveThruRPG-Bibliothek und deine Kundennummer, abgelegt unter einem
  SHA-256-Fingerabdruck deines API-Keys. Aus dem Fingerabdruck lässt sich der Key nicht zurückrechnen.\
  **Zweck:** Damit die Bibliothek nicht bei jeder Anmeldung neu von DriveThruRPG geladen werden muss. Dieser
  Zwischenspeicher wird mit dem Web-Reader des Torg Codex geteilt.\
  **Speicherdauer:** Höchstens 12 Stunden oder bis zu einem Neustart des Dienstes.

Dein API-Key selbst wird weder im Arbeitsspeicher aufbewahrt noch auf einen Datenträger geschrieben, protokolliert
oder an andere Stellen als DriveThruRPG übermittelt.

**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO.

### Verknüpfung mit deinem Nutzerprofil

Wenn du ein Nutzerprofil im Torg Codex hast, kannst du dein Discord-Konto damit verknüpfen.
Deine Profilseite zeigt einen Einmalcode; du sendest `/link <Code>` an den Bot.
Der Bot speichert dann deine Discord-ID verschlüsselt in deinem Profil und löscht den Code.
Danach nutzt der Bot dein Profil und den darin hinterlegten DriveThruRPG-API-Key, falls vorhanden, statt einer
Anmeldung im Arbeitsspeicher.
Du kannst die Verknüpfung jederzeit in deinem Profil entfernen; die Discord-ID wird dann aus dem Profil gelöscht.

**Zweck:** Nutzung des Bots mit den Publikationen, die du besitzt, ohne erneute Registrierung.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO.\
**Speicherdauer:** Der Code höchstens zehn Minuten; die Discord-ID, bis du die Verknüpfung entfernst oder dein Profil
gelöscht wird.

### Kurzlebige Daten zum Schutz und zur Beschleunigung des Dienstes

* **Daten:** Deine Discord-Nutzerkennung mit einem Zähler deiner Befehle\
  **Zweck:** Begrenzung auf eine bestimmte Zahl von Befehlen pro Minute, um Missbrauch und Überlastung zu
  verhindern.\
  **Speicherdauer:** Eine Minute.

* **Daten:** Deine Discord-Nutzerkennung mit den Namen der Einträge, die du lesen darfst\
  **Zweck:** Schnelle Namensvorschläge während der Eingabe (Autovervollständigung).\
  **Speicherdauer:** Zwei Minuten; sofort gelöscht bei `/codex logout` oder einer neuen Registrierung.

**Rechtsgrundlage:** Art. 6 Abs. 1 lit. f DSGVO.
Unser berechtigtes Interesse liegt im sicheren, stabilen und schnellen Betrieb des Dienstes.

### Protokolle und Metriken des Bots

Die Protokolle des Bots enthalten **keine** Discord-Nutzerkennungen, Benutzernamen, API-Keys, Zugangstokens und keine
Liste deiner Publikationen.
Die Anfragen an den Bot sendet Discord von seinen eigenen Servern, deine IP-Adresse erreicht uns dabei nicht.
Die Metriken des Bots, zum Beispiel die Anzahl der Befehle je Befehlsart, enthalten keine personenbezogenen Daten.
Im Übrigen gilt der Abschnitt „Technische Protokolle und Metriken“; die Protokolle werden nach 90 Tagen gelöscht.

### Antworten in Server-Kanälen

Wenn du `/codex show` in einem Server-Kanal benutzt, veröffentlicht der Bot dort für alle Mitglieder des Kanals die
Vorderseite der Karte (Name, Art, Kosmos, Werte) zusammen mit einer Erwähnung, wer den Eintrag abgefragt hat.
Die vollständige Karte siehst nur du.
Diese Nachricht wird von Discord gespeichert und ist für die Mitglieder des Kanals sichtbar, bis sie gelöscht wird.
Für die Speicherung und Löschung solcher Nachrichten gelten die Regeln von Discord und die Einstellungen des
jeweiligen Servers.
Wenn du das nicht möchtest, benutze den Bot in einer Direktnachricht.

## Benachrichtigungen

Das DCIS und der Torg Codex können dir Benachrichtigungen per E-Mail oder als Direktnachricht in Discord senden.
Der Betreiber schaltet den Versand je Dienst ein; solange er ausgeschaltet ist, versendet der Dienst nichts.

* **Anlass:** Das DCIS benachrichtigt dich über die Schiedsverfahren (Arbitrations), die dich betreffen: Du erfährst,
  dass ein Schiedsverfahren mit dir als Partei angelegt wurde, dass dir ein Schiedsverfahren als Richter zugewiesen
  wurde und dass ein Schiedsverfahren abgeschlossen wurde.
  Wenn für ein Schiedsverfahren kein Richter frei ist, benachrichtigt das DCIS die Admins.
  Der Torg Codex benachrichtigt dich nur, wenn das Laden deiner DriveThruRPG-Bibliothek im Hintergrund nach einer
  Anmeldung mit dem in deinem Nutzerprofil hinterlegten Key ohne deine Bibliothek endete; eine Anmeldung nur mit einem
  DriveThruRPG-Key hat kein Nutzerprofil und erhält keine Nachricht.
* **Daten:** Die Nachricht des DCIS enthält den Namen des Schiedsverfahrens, deine Rolle darin und einen Link zum
  Schiedsverfahren, aber weder die Klage noch das Urteil; die Einzelheiten siehst du erst nach der Anmeldung.
  Die Nachricht des Torg Codex sagt nur, dass deine Bibliothek nicht geladen wurde, und verlinkt die Anmeldung.
  Zum Zustellen liest der Dienst die E-Mail-Adresse, die Discord-ID und den bevorzugten Benachrichtigungskanal aus
  deinem Nutzerprofil.
  Er nutzt zuerst deinen bevorzugten Kanal und den anderen Kanal, wenn der bevorzugte nicht möglich ist.
  Ohne Vorgabe sendet er zuerst die Direktnachricht in Discord und nutzt die E-Mail-Adresse, wenn die
  Direktnachricht nicht möglich ist.
  Ein Nutzerprofil ohne E-Mail-Adresse und ohne Discord-ID erhält keine Nachricht.
* **Empfänger:** Für E-Mails ist das der Mail-Relay (SMTP-Server) des Betreibers der Plattform, für Direktnachrichten
  Discord (siehe „Empfänger“). Jeder Dienst hat dafür einen eigenen Discord-Bot, und die Direktnachricht setzt
  voraus, dass du mit dem Bot einen gemeinsamen Discord-Server hast.
* **Speicherdauer:** Die Dienste speichern weder die Nachricht noch eine Kopie.
  Eine Nachricht, deren Zustellung scheitert, wiederholt der Dienst im Arbeitsspeicher einige Male; sie geht beim
  Neustart des Dienstes verloren.
  Die Protokolle nennen die Nummer der Benachrichtigung, die Vorlage und das Ergebnis, aber keine E-Mail-Adresse,
  keine Discord-ID und keinen Inhalt.
  Nach der Zustellung gelten die Aufbewahrungsfristen deines E-Mail-Anbieters beziehungsweise von Discord.
* **Keine Nachverfolgung:** Die E-Mails enthalten keine Zählpixel und laden keine Bilder von fremden Servern nach.
* **Abmeldung:** Du kannst die Benachrichtigungen nicht je Anlass abschalten.
  Wenn du sie nicht erhalten möchtest, entferne die E-Mail-Adresse und die Discord-ID aus deinem Nutzerprofil oder
  schreibe an die Adresse im Abschnitt „Verantwortlicher“.

**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO, soweit wir dich über Änderungen am System informieren und dir
Statusänderungen deiner Schiedsverfahren übermitteln, die du als Nutzer des DCIS veranlasst hast oder die dich dort
betreffen.
Art. 6 Abs. 1 lit. f DSGVO, soweit wir dich in besonderen Situationen erreichen müssen.
Unser berechtigtes Interesse liegt darin, dich auch dann zu erreichen, wenn du nicht angemeldet bist.
Gegen eine Verarbeitung nach lit. f kannst du jederzeit Widerspruch einlegen (siehe „Deine Rechte“).

## Empfänger

Deine Daten werden an folgende Empfänger übermittelt, soweit das für den Dienst nötig ist:

* **Hetzner Online GmbH** (Industriestr. 25, 91710 Gunzenhausen, Deutschland): Betrieb der Server, auf denen alle
  Dienste der Plattform laufen, als Auftragsverarbeiter nach Art. 28 DSGVO.
* **Discord** (Discord Inc., USA, bzw. die in der Discord-Datenschutzerklärung für deinen Wohnsitz genannte
  Gesellschaft): Discord übermittelt die Interaktionen an den Bot und stellt dessen Antworten zu. Discord ist dafür
  selbst verantwortlich.
  Discord stellt außerdem die Direktnachrichten des DCIS zu (siehe „Benachrichtigungen“).
  Veröffentlicht Core Earth News einen Artikel auf Discord, erhält Discord den vollständigen Artikel mit seinen Bildern.
  Nennt der Artikel deinen Agenten, sind darin auch dessen Daten enthalten: Name, Beschreibung, Fraktion,
  Erfahrungspunkte und der Link auf seine Seite im DCIS.
  Das geschieht nur mit deiner Einwilligung (siehe „Deine Einwilligung: dein Agent in Core Earth News“).
* **Mail-Relay des Betreibers der Plattform**: Zustellung der E-Mail-Benachrichtigungen des DCIS an die Adresse in deinem
  Nutzerprofil, als Auftragsverarbeiter nach Art. 28 DSGVO.
* **DriveThruRPG** (Betreiber der Plattform DriveThruRPG, USA): Empfänger deines API-Keys bei der Anmeldung im
  Torg Codex oder im Bot oder wenn der Torg Codex den in deinem Nutzerprofil hinterlegten Key nutzt, und Quelle deiner
  Bibliotheksdaten. DriveThruRPG ist dafür selbst verantwortlich.
* **Betreiber externer Bildserver**: Wenn ein Porträt im DCIS über eine externe Adresse eingebunden ist, erhält dieser
  Server beim Anzeigen die IP-Adresse des Betrachters.

* **IAM-System von pandur.org**: führt deine registrierten Accounts und meldet dich bei der Plattform an.
  <!-- CEN begin (ADR-071, AI assistance and authors; moves to the legal texts of CEN, package 7b) -->
* **Anthropic, PBC** (USA): schreibt und übersetzt auf Anfrage eines Redakteurs Texte von Core Earth News, als
  Auftragsverarbeiter nach Art. 28 DSGVO (siehe „Schreiben und Übersetzen mit KI“).
  <!-- CEN end -->

Innerhalb der Plattform ist der Anmeldedienst Teil des Anmeldevorgangs, den du selbst auslöst.
Innerhalb der Plattform sehen andere Nutzer deine Daten nur nach den Regeln, die oben beim DCIS und bei Core Earth News
beschrieben sind.
Eine Weitergabe an andere Dritte, zu Werbezwecken oder ein Verkauf deiner Daten findet nicht statt.

## Übermittlung in Drittländer

Die Server der Plattform stehen in Deutschland und Finnland, also in der Europäischen Union.
Discord und DriveThruRPG haben ihren Sitz in den USA.
Für Unternehmen, die nach dem EU-US Data Privacy Framework zertifiziert sind, besteht ein Angemessenheitsbeschluss
der Europäischen Kommission (Art. 45 DSGVO).
Soweit ein Empfänger nicht zertifiziert ist, erfolgt die Übermittlung, weil sie für die Erbringung des von dir
angeforderten Dienstes erforderlich ist (Art. 49 Abs. 1 lit. b DSGVO): Ohne Übermittlung an Discord kann der Bot nicht
antworten, ohne Übermittlung an DriveThruRPG kann der Torg Codex deine Bibliothek nicht lesen.
Eine Direktnachricht des DCIS stellt Discord zu; die Übermittlung ist erforderlich, um dich über die Änderungen am
System und die Statusänderungen zu benachrichtigen (Art. 49 Abs. 1 lit. b DSGVO, soweit kein Angemessenheitsbeschluss
besteht).
Artikel von Core Earth News, die deinen Agenten nennen, gehen nur mit deiner Einwilligung an Discord (Art. 6 Abs. 1 lit. a
DSGVO).
<!-- CEN begin (ADR-071, AI assistance and authors; moves to the legal texts of CEN, package 7b) -->
Anthropic hat seinen Sitz in den USA; die Anfragen der Redakteure von Core Earth News gehen auf Grundlage des EU-US Data
Privacy Framework oder der Standardvertragsklauseln an Anthropic (siehe „Schreiben und Übersetzen mit KI“).
<!-- CEN end -->
Eine E-Mail geht über den Mail-Relay des Betreibers der Plattform an dein E-Mail-Postfach; der Anbieter deines
Postfachs kann in einem Drittland sitzen, darauf haben wir keinen Einfluss.

## Speicherdauer im Überblick

* Sitzung und Anmeldung im Torg Codex: bis zur Abmeldung oder bis die Sitzung endet; mit dem Anmeldedienst nach
  30 Minuten ohne Aktivität, nur mit dem DriveThruRPG-API-Key spätestens nach 12 Stunden.
* Bibliothek im Zwischenspeicher und Anmeldung im Bot: höchstens 12 Stunden.
* Hinweise zum Laden der Bibliothek: höchstens eine Stunde.
* Zähler und Namensvorschläge des Bots: eine Minute und zwei Minuten.
* Benachrichtigungen des DCIS: keine Speicherung; eine fehlgeschlagene Zustellung wird nur im Arbeitsspeicher
  wiederholt.
* Cookie `TORG_CONSENT`: ein Jahr.
* Cookie `TORG_LANG`: bis zum Schließen des Browsers; mit deiner Einwilligung ein Jahr.
* Cookie `TORG_TZ`: nur mit deiner Einwilligung, ein Jahr.
* Liste der letzten Meldungen im Browser: bis zum Schließen des Tabs oder bis zur Abmeldung.
* Technische Protokolle: 90 Tage.
* Nutzerprofil im Torg Codex mit seinen API-Keys, seiner Historie und dem Prüfprotokoll der Redaktion: solange das
  Konto besteht; Löschung drei Jahre nach dem Schließen.
* DriveThruRPG-API-Key im Nutzerprofil: bis du ihn löschst oder das Profil gelöscht wird.
* Discord-Verknüpfungscodes: höchstens zehn Minuten.
* Nutzerprofil im DCIS mit seinen API-Keys und seiner Historie: solange das Konto besteht; Löschung drei Jahre nach dem
  Schließen.
* Einwilligung zur Nennung eines Agenten in Core Earth News: bis zum Widerruf, bis zur Zuordnung zu einem anderen
  Führungsoffizier, bis zur Löschung des Agenten oder bis zum Schließen des Kontos.
* Nachweis einer solchen Einwilligung: bis drei Jahre nach der Löschung des Nutzerprofils, gerechnet bis zum Jahresende;
  bei einem Rechtsstreit, bis ein Admin die Sperre aufhebt.
* Nutzerprofil in Core Earth News mit seiner Historie: solange das Konto besteht; Löschung drei Jahre nach dem Schließen.
* Entwürfe in Core Earth News, die niemand bearbeitet: 30 Tage nach der letzten Änderung; Entwürfe zu
  Entscheidungspunkten ohne feste Frist.
* Kopien der Daten des DCIS in Core Earth News ohne Artikel: 90 Tage nach der letzten Nachricht des DCIS; die Kopie eines
  Agenten bleibt, solange ein Artikel auf ihn verlinkt oder die Einwilligung für ihn besteht.
* Bearbeitete Artikel, ihre Bilder und die Systeminformationen in Core Earth News: ohne feste Frist.
  <!-- CEN begin (ADR-071, AI assistance and authors; moves to the legal texts of CEN, package 7b) -->
* Namen der Verfasser der Artikel in Core Earth News: ohne feste Frist, auch nach der Löschung des Nutzerprofils.
* Anfragen an den KI-Dienst von Core Earth News: von Core Earth News nicht gespeichert; bei Anthropic höchstens 30 Tage.
  <!-- CEN end -->
* Als gelöscht markierte Objekte: Pseudonymisierung und Löschung innerhalb von 14 Tagen, sobald sie für die Kampagne
  nicht mehr notwendig sind.
* Inhalte der gemeinsamen Kampagne: ohne feste Frist, solange die Kampagne auf der Plattform geführt wird; nach der
  Löschung deines Kontos ohne Verbindung zu dir.

## Pflicht zur Bereitstellung

Die Nutzung der Plattform ist freiwillig.
Ohne Anmeldung zeigt der Torg Codex nur die kostenlosen Inhalte und das DCIS nur die öffentlichen Daten.
Wenn du deinen API-Key nicht angibst, kann der Torg Codex deine gekauften Publikationen nicht freischalten.
Das Hinterlegen des API-Keys in deinem Nutzerprofil ist freiwillig; ohne es gibst du den Key bei der Anmeldung ein.
Ohne Konto beim Anmeldedienst kannst du im DCIS keine Beiträge schreiben.
Core Earth News kannst du ohne Konto lesen; nur für die Redaktion und die Verwaltung brauchst du eines.
Die Einwilligung zur Nennung deines Agenten in Core Earth News ist freiwillig; ohne sie nutzt du das DCIS genauso wie mit
ihr.

## Keine automatisierte Entscheidung und kein Profiling

Die Plattform prüft automatisch, ob du eine Publikation besitzt und welche Rollen du hast, und zeigt dir
dementsprechend Inhalte oder einen Hinweis.
Das ist keine Entscheidung mit rechtlicher Wirkung im Sinne von Art. 22 DSGVO.
Ein Profiling findet nicht statt.

## Deine Rechte

Du hast nach der DSGVO folgende Rechte:

* **Auskunft** über die zu dir verarbeiteten Daten (Art. 15 DSGVO),
* **Berichtigung** unrichtiger Daten (Art. 16 DSGVO); deinen Namen im DCIS, im Torg Codex und in Core Earth News kannst du
  selbst ändern,
* **Löschung** (Art. 17 DSGVO): Mit `/codex logout` löschst du deine Anmeldung im Bot sofort selbst, mit der Abmeldung
  deine Sitzung im Torg Codex; den DriveThruRPG-API-Key, die API-Keys und die Discord-Verknüpfung in deinem
  Nutzerprofil löschst du selbst; zur Löschung deines Kontos siehe oben,
* **Einschränkung der Verarbeitung** (Art. 18 DSGVO),
* **Datenübertragbarkeit** (Art. 20 DSGVO),
* **Widerspruch** gegen Verarbeitungen auf Grundlage von Art. 6 Abs. 1 lit. f DSGVO aus Gründen, die sich aus deiner
  besonderen Situation ergeben (Art. 21 DSGVO),
* **Widerruf** einer Einwilligung jederzeit mit Wirkung für die Zukunft (Art. 7 Abs. 3 DSGVO); auf deiner Einwilligung
  beruht die Nennung deiner Agenten in Core Earth News.
  Du widerrufst sie selbst am Agenten im DCIS.

Da der Bot und der Web-Reader Daten nur kurzzeitig halten, liegen zum Zeitpunkt deiner Anfrage oft keine Daten mehr
zu dir vor.
Für Anfragen schreib uns an info@paladins-inn.de.

Du hast außerdem das Recht, dich bei einer Datenschutz-Aufsichtsbehörde zu beschweren (Art. 77 DSGVO), insbesondere in
dem Mitgliedstaat deines Aufenthaltsorts, deines Arbeitsplatzes oder des mutmaßlichen Verstoßes.
Für uns zuständig ist:

Der Hessische Beauftragte für Datenschutz und Informationsfreiheit\
Gustav-Stresemann-Ring 1, 65189 Wiesbaden\
<https://datenschutz.hessen.de>

## Datensicherheit

Alle Verbindungen zur Plattform sowie zwischen der Plattform, Discord und DriveThruRPG sind per TLS verschlüsselt.
Der Bot nimmt nur Anfragen an, die Discord signiert hat.
Die Dienste speichern Zugangs- und Kontaktdaten nur verschlüsselt (AES-256 im GCM-Modus): E-Mail-Adressen,
Discord-IDs und die in Nutzerprofilen hinterlegten DriveThruRPG-API-Keys.
Die Schlüssel dieser Verschlüsselung liegen getrennt von der Datenbank.
Von API-Keys und Discord-Verknüpfungscodes speichern die Dienste nur einen schlüsselgebundenen Prüfwert, aus dem sich der
Key oder der Code nicht zurückrechnen lässt.
Die Dienste speichern keine Passwörter.
Die Dienste prüfen bei jedem Zugriff deine Rollen und deine Eigentümerschaft.
Deinen DriveThruRPG-API-Key speichern wir nur, wenn du ihn in deinem Nutzerprofil hinterlegst.
Wenn du deinen API-Key versehentlich öffentlich gepostet hast, erzeuge bitte bei DriveThruRPG einen neuen Key; der
alte ist dann ungültig.

## Minderjährige

Die Plattform richtet sich nicht an Kinder.
Den Bot dürfen nur Personen nutzen, die Discord nach den Discord-Bedingungen nutzen dürfen.
Wir verarbeiten nicht wissentlich Daten von Kindern unter 16 Jahren ohne Einwilligung der Sorgeberechtigten
(Art. 8 DSGVO).

## Änderungen dieser Datenschutzerklärung

Wir passen diese Datenschutzerklärung an, wenn sich die Plattform oder die Rechtslage ändert.
Es gilt jeweils die hier veröffentlichte Fassung; das Datum oben zeigt den Stand.
