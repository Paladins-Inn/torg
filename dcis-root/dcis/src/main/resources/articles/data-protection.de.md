---
title: 'Datenschutzerklärung des Delphi Council Information System (DCIS)'
id: e2f4b6a0-6c1d-4f0e-9a51-7d3c2b8a1f10
---

**Hinweis:** Nur diese deutsche Fassung ist rechtlich verbindlich. Die [englische Übersetzung](/articles/data-protection?lang=en) wird nur als Annehmlichkeit angeboten.

Stand: 1. Januar 2027

Diese Datenschutzerklärung informiert dich darüber, welche personenbezogenen Daten verarbeitet werden, wenn du das
**Delphi Council Information System (DCIS)** nutzt, zu welchen Zwecken das geschieht und welche Rechte du nach der
Datenschutz-Grundverordnung (DSGVO) hast.
Das DCIS ist die Verwaltung der gemeinsamen Kampagne mit Fraktionen, Agenten, Missionen, Briefings, Debriefs,
Berichten und Notizen an Agenten, mit seinem Web-Interface, seiner Schnittstelle (REST-API), seinem Zugang für
KI-Assistenten (MCP) und seinem Discord-Bot.

Das DCIS ist ein Dienst der Torg-Plattform (Torganized Play).
Diese Datenschutzerklärung gilt nur für das DCIS.
Die anderen Dienste der Torg-Plattform haben eigene Datenschutzerklärungen und Nutzungsbedingungen:

* der **Torg Codex**: [Datenschutzerklärung](https://torg-codex.com/articles/data-protection) und
  [Nutzungsbedingungen](https://torg-codex.com/articles/terms-of-service),
* **Core Earth News (CEN)**: [Datenschutzerklärung](https://www.core-earth-news.de/articles/data-protection) und
  [Nutzungsbedingungen](https://www.core-earth-news.de/articles/terms-of-service).

Für Discord gilt die Datenschutzerklärung von Discord.
Die [Nutzungsbedingungen](/articles/terms-of-service) regeln die Nutzung des DCIS, das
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

Das DCIS ist so gebaut, dass es so wenig Daten wie möglich verarbeitet:

* Lesen ist ohne Anmeldung möglich.
  Das DCIS zeigt ohne Anmeldung die öffentlichen Daten der Kampagne.
* Zugangsdaten werden **nur verschlüsselt** gespeichert, Passwörter gar nicht.
  Von den API-Keys eines Nutzerprofils speichern wir nur einen schlüsselgebundenen Prüfwert (Digest), nie den Key selbst.
* Meldest du dich über den Anmeldedienst an, legt das DCIS ein Nutzerprofil für dich an.
  Deine E-Mail-Adresse und deine Discord-ID sind darin verschlüsselt gespeichert.
* Core Earth News darf deinen Agenten **nur mit deiner Einwilligung** nennen.
  Sie ist ausgeschaltet, bis du sie im DCIS erteilst (siehe „Deine Einwilligung: dein Agent in Core Earth News“).
* Wir setzen keine Cookies oder Werkzeuge zur Analyse, zur Werbung oder zur Verfolgung deines Verhaltens ein.
* API-Keys, Zugangstokens und die Kennung deiner Sitzung erscheinen *weder in Protokollen noch in Metriken*.

## Hosting

Das DCIS läuft auf Servern der Hetzner Online GmbH, Industriestr. 25, 91710 Gunzenhausen, Deutschland.
Hetzner betreibt diese Server für uns als Auftragsverarbeiter nach Art. 28 DSGVO.
Mit Hetzner besteht ein Vertrag zur Auftragsverarbeitung (AV-Vertrag) vom 22.12.2026 mit den technischen und
organisatorischen Maßnahmen (TOM).
Die Server stehen in den Rechenzentren in Falkenstein (Deutschland) und in Finnland.
Dort liegen auch die Datenbank, der Sitzungsspeicher und die Protokolle.

Der Anmeldedienst, über den du dich mit einem Nutzerprofil beim DCIS anmeldest, ist das Identitäts- und
Zugriffsverwaltungssystem (IAM-System, Keycloak) von pandur.org.
Dein Konto dort ist ein registrierter Account (siehe „Anmeldung über den Anmeldedienst“).

## Aufruf der Webseiten und Schnittstellen

### Verbindungsdaten

Wenn du eine Seite oder eine Schnittstelle des DCIS aufrufst, übermittelt dein Gerät technisch notwendige Daten,
zum Beispiel deine IP-Adresse, die aufgerufene Adresse, Datum und Uhrzeit, die bevorzugte Sprache und die Kennung
deines Browsers.

**Zweck:** Auslieferung der angeforderten Inhalte und sicherer Betrieb.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO, soweit du das DCIS nach den Nutzungsbedingungen nutzt, im Übrigen
Art. 6 Abs. 1 lit. f DSGVO (sicherer und stabiler Betrieb).\
**Speicherdauer:** Das DCIS schreibt deine IP-Adresse nicht in seine Protokolle.
Der Ingress, der die Anfragen an das DCIS weiterleitet, protokolliert IP-Adressen, um technische Störungen zu
beheben. Wir löschen diese Protokolle nach 90 Tagen.
Derzeit führen wir keine dauerhaft gespeicherten Protokolle.

### Cookies und Speicher im Browser

Beim ersten Besuch fragt dich das DCIS, welche optionalen Cookies es setzen darf.
Vor deiner Entscheidung setzt es keines davon.
Deine Auswahl kannst du jederzeit in den [Cookie-Einstellungen](/torg/cookies?returnTo=/articles/data-protection) ändern
oder widerrufen; der Link steht auch am Ende jeder Seite.
Mit einem Nutzerprofil findest du sie dort im Tab **Cookie-Einstellungen**.

**Notwendige Cookies und Browserspeicher** braucht das DCIS, um zu funktionieren.
Du kannst sie nicht abschalten:

* **Daten:** Sitzungs-Cookie mit einer zufälligen Sitzungskennung\
  **Zweck:** Damit der Server deine Anmeldung und deine Auswahl (zum Beispiel die Fraktion) von Seite zu Seite erkennt,
  und zum Schutz von Formularen gegen gefälschte Anfragen.\
  **Speicherdauer:** Bis zur Abmeldung oder bis die Sitzung endet. Eine Sitzung mit einer Anmeldung über den
  Anmeldedienst endet nach 30 Minuten ohne Aktivität.

* **Daten:** Cookie `TORG_CONSENT` mit deiner Entscheidung über die optionalen Cookies, ohne Kennung deiner Person oder
  deines Browsers\
  **Zweck:** Damit das DCIS deine Entscheidung beachtet und nicht auf jeder Seite neu fragt.
  Jeder Dienst der Torg-Plattform setzt sein eigenes Cookie.
  Wir speichern deine Entscheidung nur in deinem Browser, nicht auf unseren Servern.\
  **Speicherdauer:** Ein Jahr.

* **Daten:** Cookie `TORG_LANG` mit der Sprache, die du ausgewählt hast\
  **Zweck:** Anzeige des DCIS in deiner Sprache.
  Das Cookie entsteht nur, wenn du selbst auf unserer Seite eine Sprache auswählst.\
  **Speicherdauer:** Bis du den Browser schließt; mit deiner Einwilligung länger, siehe unten.

* **Daten:** Liste der letzten Meldungen des DCIS im Sitzungsspeicher deines Browsers (`sessionStorage`), wenn du
  angemeldet bist: höchstens 20 Einträge mit Titel, Text, Uhrzeit und gegebenenfalls einem Link, dazu ein Prüfwert, der
  die Liste deiner Anmeldung zuordnet.\
  **Zweck:** Damit du Meldungen, zum Beispiel über eine gespeicherte Änderung, über die Glocke noch einmal nachlesen
  kannst.
  Die Liste bleibt in deinem Browser; wir erhalten sie nicht.\
  **Speicherdauer:** Bis du den Browser-Tab schließt, nach der Abmeldung wieder eine Seite des DCIS öffnest oder sich
  im selben Tab jemand anderes anmeldet.

**Rechtsgrundlage der notwendigen Cookies und Speicher:** § 25 Abs. 2 Nr. 2 TDDDG für das Speichern und Auslesen im
Browser, weil es für den von dir gewünschten Dienst unbedingt erforderlich ist; für die weitere Verarbeitung Art. 6
Abs. 1 lit. b DSGVO.

**Optionale Cookies** setzen wir nur mit deiner Einwilligung.
Ohne sie kannst du das DCIS uneingeschränkt nutzen; du siehst Zeiten dann in UTC, wenn dein Nutzerprofil keine
andere Zeitzone enthält:

* **Daten:** Cookie `TORG_LANG` mit der Sprache, die du ausgewählt hast, über das Ende der Browsersitzung hinaus\
  **Zweck:** Damit das DCIS bei deinem nächsten Besuch in deiner Sprache erscheint.
  Mit deiner Einwilligung merkt sich das Cookie auch die Sprache eines Links mit Sprachangabe, den du öffnest.\
  **Speicherdauer:** Ein Jahr, oder bis du deine Einwilligung widerrufst.

* **Daten:** Cookie `TORG_TZ` des DCIS mit der Zeitzone deines Browsers, zum Beispiel `Europe/Berlin`\
  **Zweck:** Anzeige von Datum und Uhrzeit in deiner Zeitzone und Vorbelegung der Zeitzone, wenn das DCIS ein neues
  Nutzerprofil für dich anlegt.
  Jeder Dienst der Torg-Plattform setzt sein eigenes Cookie.\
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

Die Protokolle des DCIS enthalten bei Änderungen von Daten die ID deines Nutzerprofils, die Kennungen der geänderten
Datenobjekte und Rollennamen, damit wir Fehler und Missbrauch nachvollziehen können.
Wenn du nicht angemeldet bist, steht dort „anonymous“.
Sie enthalten keine Namen, Benutzernamen, E-Mail-Adressen und Discord-IDs.

Zusätzlich erfassen die Server zusammengefasste Betriebskennzahlen (Metriken), zum Beispiel die Anzahl der Aufrufe
je Seite. Sie enthalten keine personenbezogenen Daten.

**Rechtsgrundlage:** Art. 6 Abs. 1 lit. f DSGVO (Sicherheit, Fehleranalyse und Stabilität des Dienstes).\
**Speicherdauer der Protokolle:** 90 Tage.

## Anmeldung über den Anmeldedienst

Beim DCIS meldest du dich mit einem Nutzerprofil über den Anmeldedienst an, das IAM-System (Keycloak) von pandur.org.
Dort hast du einen registrierten Account.
Mit diesem einen Konto meldest du dich bei allen Diensten der Torg-Plattform an.
Der Anmeldedienst speichert dein Konto: deinen Benutzernamen, deinen Namen, deine E-Mail-Adresse, deine Zugangsdaten
und die Gruppen, die deine Rollen festlegen.

Bei der Registrierung und bei der nächsten Anmeldung nach einer Änderung fragt dich der Anmeldedienst einmal, ob du die
Nutzungsbedingungen aller Dienste der Torg-Plattform annimmst und ihre Datenschutzerklärungen zur Kenntnis genommen
hast.
Er verlinkt dafür die Texte aller Dienste und speichert die Fassung, die du bestätigt hast, bei deinem Konto.

Bei der Anmeldung übermittelt der Anmeldedienst dem DCIS in einem signierten Token:

* den Aussteller (die Adresse des Anmeldedienstes) und das Subject (eine dauerhafte Kennung deines Kontos),
* deinen Benutzernamen und deinen Namen,
* deine E-Mail-Adresse,
* deine Gruppen und Rollen.

**Zweck:** Sichere Anmeldung und Prüfung deiner Berechtigungen.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO.\
**Speicherdauer:** Das Konto beim Anmeldedienst besteht, bis es gelöscht wird; du kannst die Löschung jederzeit bei
uns verlangen.
Das DCIS speichert die Token selbst nur in der Sitzung.

## Delphi Council Information System (DCIS)

### Lesen ohne Anmeldung

Ohne Anmeldung kannst du die öffentlichen Daten der Kampagne lesen.
Dabei entstehen nur die Verbindungsdaten, Cookies und Protokolle, die oben beschrieben sind.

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
Die E-Mail-Adresse und die Discord-ID dienen der Kontaktaufnahme in Fragen deines Kontos und dem Versand der
Benachrichtigungen, die im Abschnitt „Benachrichtigungen“ beschrieben sind.\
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

Programme können die Schnittstelle (REST-API) des DCIS mit einem Token des Anmeldedienstes oder mit einem API-Key
deines Nutzerprofils im Header `X-API-Key` nutzen.
Bei der ersten Anfrage mit einem Token legt das DCIS dein Profil an, spätere Anfragen gleichen es ab wie eine Anmeldung.
Damit nicht jede Anfrage die Datenbank liest, merkt sich das DCIS im Arbeitsspeicher, welches Profil zu welcher
Token-Identität gehört (Aussteller, Subject, Benutzername, Name, E-Mail-Adresse und Rollen).
Dieser Zwischenspeicher fasst höchstens 1024 Einträge, verdrängt den am längsten nicht genutzten Eintrag zuerst und
ist nach einem Neustart leer.

**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO.

### Zugriff für KI-Assistenten (MCP)

Das DCIS bietet KI-Assistenten (zum Beispiel Claude) einen Zugang über das Model Context Protocol (MCP) unter den
Adressen `/mcp` und `/mcp/sso`.
Ein Assistent kann dort ohne Anmeldung die öffentliche Ansicht der Kampagne abrufen.
Mit einem API-Key deines Nutzerprofils im Header `X-API-Key` (unter `/mcp`) oder mit einem Token des Anmeldedienstes
(nur unter `/mcp/sso`) handelt er mit den Rechten der Rollen deines Profils.
Die Werkzeuge des MCP-Zugangs liefern genau das, was das Web-Interface und die Schnittstelle derselben Rolle zeigen,
mit denselben Sichtbarkeitsregeln.
Der MCP-Zugang legt keine Sitzung an und setzt keine Cookies.
Er bietet keine Funktionen für API-Keys, Discord-Verknüpfungscodes, das Schließen des eigenen Kontos und Löschläufe.

* **Daten:** Bei Aufrufen ohne Anmeldung deine IP-Adresse, sonst die ID deines Nutzerprofils, jeweils mit einem Zähler
  der Aufrufe\
  **Zweck:** Begrenzung der Aufrufe je Minute und je Instanz des DCIS, um Missbrauch und Überlastung zu verhindern.\
  **Speicherdauer:** Nur im Arbeitsspeicher, eine Minute.

* **Daten:** Metriken mit Anzahl und Dauer der Aufrufe je Werkzeug, Ergebnis und Art des Aufrufers (anonym, API-Key,
  Anmeldung)\
  **Zweck:** Betrieb und Fehleranalyse.
  Die Metriken enthalten keine personenbezogenen Daten.

* **Daten:** Protokolleintrag zu jedem Aufruf eines schreibenden Werkzeugs mit dem Werkzeug, der Art des Aufrufers, der
  ID des Nutzerprofils und dem Ergebnis, nie mit den Argumenten des Aufrufs.
  Lesende Aufrufe protokolliert das DCIS nur auf der Stufe „debug“, die im Betrieb nicht aktiv ist.\
  **Zweck:** Nachvollziehbarkeit von Änderungen, Fehleranalyse und Abwehr von Missbrauch.\
  **Speicherdauer:** 90 Tage wie die übrigen Protokolle.

Den KI-Assistenten wählst und betreibst du selbst.
Was du ihm sendest und was er von unserem Server erhält, verarbeitet sein Anbieter in eigener Verantwortung nach seinen
eigenen Bedingungen.
Wir geben selbst keine Daten an den Anbieter des Assistenten weiter.

**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO für die Nutzung, die du veranlasst; Art. 6 Abs. 1 lit. f DSGVO für die
Begrenzung der Aufrufe und die Protokolle (sicherer und stabiler Betrieb, Nachvollziehbarkeit von Änderungen).

### Verknüpfung mit Discord

Das DCIS hat einen eigenen Discord-Bot.
Er dient dazu, dein Discord-Konto mit deinem Nutzerprofil zu verknüpfen, und stellt die Direktnachrichten der
Benachrichtigungen zu (siehe „Benachrichtigungen“).
Deine Profilseite zeigt einen Einmalcode; du sendest `/link <Code>` an den Bot des DCIS.

Wenn du den Befehl verwendest, übermittelt Discord eine sogenannte Interaktion an unseren Server.
Sie enthält deine Discord-Nutzerkennung (User-ID) und deinen Benutzernamen, die Kennung des Servers (Guild), falls du den
Befehl in einem Server-Kanal benutzt, den Befehl mit dem Code und ein Antwort-Token, mit dem der Bot dir antworten kann;
Discord begrenzt seine Gültigkeit auf 15 Minuten.
Jede Interaktion ist von Discord signiert.
Der Bot prüft diese Signatur und verwirft Anfragen, die nicht von Discord stammen oder älter als fünf Minuten sind.
Benutzername, Server-Kennung und Antwort-Token werden nicht gespeichert, sondern nur für die Antwort verwendet.

* **Daten:** Ein schlüsselgebundener Prüfwert des Codes zusammen mit dem Bezug zu deinem Profil; nie der Code selbst\
  **Zweck:** Prüfung des Codes.\
  **Speicherdauer:** Der Code gilt zehn Minuten; er wird nach seiner Nutzung oder nach seinem Ablauf gelöscht.

* **Daten:** Deine Discord-ID, verschlüsselt in deinem Profil gespeichert; damit ein Discord-Konto nicht mit zwei
  Profilen verknüpft wird, zusätzlich ein schlüsselgebundener Prüfwert der Discord-ID, aus dem sich die Kennung nicht
  zurückrechnen lässt\
  **Zweck:** Zustellung der Direktnachrichten an dich.\
  **Speicherdauer:** Bis du die Verknüpfung in deinem Profil entfernst oder dein Profil gelöscht wird.

* **Daten:** Deine Discord-Nutzerkennung mit einem Zähler deiner Befehle, nur im Arbeitsspeicher\
  **Zweck:** Begrenzung der Befehle je Minute, damit niemand Codes durch Ausprobieren erraten kann.\
  **Speicherdauer:** Eine Minute.

Die Protokolle des Bots nennen nur das Ergebnis eines Befehls, keine Discord-Nutzerkennung und keinen Code.
Die Anfragen an den Bot sendet Discord von seinen eigenen Servern, deine IP-Adresse erreicht uns dabei nicht.

**Rechtsgrundlage:** Art. 6 Abs. 1 lit. b DSGVO; für die Begrenzung der Befehle Art. 6 Abs. 1 lit. f DSGVO (sicherer
Betrieb).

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
* **Porträts**: Ein hochgeladenes Bild speichert das DCIS zusammen mit der internen Kennung (UUID) deines Nutzerprofils
  als Eigentümer.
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

### Schreiben mit KI bei Wendepunkten

Orgas können einen KI-Dienst einen Wendepunkt auswerten und beim Schreiben seiner Texte helfen lassen.
Den KI-Dienst stellt **Anthropic Ireland, Limited** (6th Floor, South Bank House, Barrow Street, Dublin 4, D04 TR29,
Irland) bereit.
Nur ein Knopf einer Orga startet eine Anfrage; das DCIS sendet nie von sich aus Daten.

![Datenfluss beim Auswerten eines Wendepunkts mit KI: Eine Orga drückt einen Knopf, das DCIS sendet die Inhalte an Anthropic Ireland als externen Dienstleister, Anthropic und seine Unterauftragsverarbeiter verarbeiten sie auch in Drittländern, und der Vorschlag kommt zur Orga zurück](image:e500542b-80e3-4c7f-949b-369eebca979a)

* **Was an Anthropic geht:** zum Auswerten des Wendepunkts alle Daten des Wendepunkts und der Missionen, Briefings,
  Debriefs, Berichte und Notizen an Agenten, die zu ihm gehören.
  Dazu gehören die Daten der beteiligten Agenten, die Namen in diesen Einträgen, die Ergebnisse, die Freitexte und die
  internen Notizen dieser Einträge.
* **Auch dein Agent:** War dein Agent an einer dieser Missionen beteiligt, können seine Daten an Anthropic gehen.
  Das gilt unabhängig davon, ob du der Nennung in Core Earth News zugestimmt hast; diese Einwilligung betrifft nur
  Core Earth News.
* **Was nicht an Anthropic geht:** Kontaktdaten und Zugangsdaten.
* **Datenminimierung:** Eine Anfrage enthält den einen Wendepunkt und die Einträge, die zu ihm gehören, nicht die ganze
  Kampagne.
* **Keine Pseudonymisierung:** Das DCIS ersetzt keine Namen durch Platzhalter.
  Die Namen der Agenten und die Namen in den Einträgen gehen so, wie sie dort stehen.
* **Freitext:** Beschreibungen, Debriefs, Berichte und Notizen können Personen nennen.
  Das DCIS kann solche Namen nicht erkennen.
* **Ergebnis:** Die Antwort ist ein Vorschlag.
  Nur eine Orga übernimmt und speichert ihn.
* **Training und Rechte:** Anthropic darf seine Modelle nicht mit den Daten trainieren und beansprucht keine Rechte an
  den Ergebnissen.
* **Protokolle und Metriken:** Das DCIS protokolliert keine Anfrage und keine Antwort.
  Es zählt die Anfragen, ihre Dauer und die Tokens, ohne Inhalte.

**Zweck:** Unterstützung der Orgas beim Schreiben der Texte der gemeinsamen Kampagne.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. f DSGVO (unser Interesse, die Ergebnisse vieler Missionen mit wenig Aufwand zu
einer Weltgeschichte der gemeinsamen Kampagne auszuwerten).
Dieser Verarbeitung kannst du aus Gründen widersprechen, die sich aus deiner besonderen Situation ergeben (Art. 21
DSGVO).\
**Empfänger und Übermittlung:** Anthropic verarbeitet die Daten als unser Auftragsverarbeiter nach Art. 28 DSGVO.
Dabei verarbeitet Anthropic sie auch in den USA und in anderen Ländern, gemeinsam mit der Anthropic, PBC
(San Francisco, USA) und weiteren [Unterauftragsverarbeitern](https://trust.anthropic.com/subprocessors).
Anthropics Liste nennt Cloud-Anbieter, die weltweit arbeiten, und Dienste in den USA, Kanada und Südafrika.
Die Übermittlung in diese Länder stützt sich auf die Standardvertragsklauseln der Europäischen Kommission
(Art. 46 Abs. 2 lit. c DSGVO).
Sie sind Teil des [Auftragsverarbeitungsvertrags](https://www.anthropic.com/legal/data-processing-addendum) von
Anthropic.\
**Speicherdauer:** Das DCIS speichert keine Anfrage und keine Antwort.
Anthropic löscht sie innerhalb von 30 Tagen.
Stellt Anthropic fest, dass eine Anfrage gegen seine [Nutzungsrichtlinie](https://www.anthropic.com/legal/aup)
verstößt, bewahrt es Anfrage und Antwort bis zu zwei Jahre und die Ergebnisse seiner Sicherheitsprüfung bis zu sieben
Jahre auf.
Länger speichert Anthropic die Daten auch, wenn das Gesetz es verlangt.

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
Die [Nutzungsbedingungen](/articles/terms-of-service) regeln die Rechte an deinen Beiträgen.

**Rechtsgrundlage:** Für das Aufbewahren der Inhalte der Kampagne Art. 6 Abs. 1 lit. f DSGVO.
Unser berechtigtes Interesse und das der anderen Teilnehmenden liegt in einer vollständigen und widerspruchsfreien
gemeinsamen Kampagne.
Für das Aufbewahren wegen eines Rechtsstreits Art. 17 Abs. 3 lit. e DSGVO.

### Fraktionen und Kosmen aus dem Torg Codex

Das DCIS übernimmt die Fraktionen und die Kosmen der Kampagne automatisch aus dem Torg Codex.
Diese Nachrichten enthalten nur, was ein Leser des Torg Codex ohne Anmeldung sieht, und keine personenbezogenen Daten.

## Deine Einwilligung: dein Agent in Core Earth News

> **Kurz gesagt:** Core Earth News darf deinen Agenten nur nennen, wenn du es erlaubst.
> Ohne deine Erlaubnis veröffentlicht es keinen Artikel über ihn.
> Du kannst sie jederzeit widerrufen.
> Artikel, die bis dahin veröffentlicht sind, bleiben bestehen.

Core Earth News ist das Nachrichtenportal der Torg-Plattform, das über die gemeinsame Kampagne berichtet.
Du erteilst, widerrufst und belegst die Einwilligung im DCIS; dieser Abschnitt beschreibt sie vollständig.

![Weg der Einwilligung: Der Führungsoffizier willigt im DCIS ein, das DCIS speichert den Nachweis und informiert Core Earth News, ein Redakteur prüft und veröffentlicht Artikel, der KI-Dienst erhält Daten nur ab Fassung 2026-12-31 mit Platzhaltern, und ein Widerruf ist jederzeit möglich](image:ccceeff8-029b-4b24-954e-dc3d7b2d2560)

**Deine Rechte an Texten und Bildern:** Dein Urheberrecht bleibt bei dir.
Das Nutzungsrecht richtet sich nach § 6 der [Nutzungsbedingungen](/articles/terms-of-service).

**Was du erlaubst:** Core Earth News darf deinen Agenten in allen Artikeln über die Kampagne nennen, zum Beispiel in einem
Artikel über ihn, über eine Mission, über einen Bericht oder über eine Notiz an Agenten.
Alle Leser sehen die veröffentlichten Artikel, auch ohne Konto.
Core Earth News darf diese Artikel vollständig auf seiner Webseite und auf Discord veröffentlichen und sie vollständig an
die anderen Systeme von Torganized Play senden.
Torganized Play kann Artikel auf Discord nur ändern oder zurückziehen, solange es Zugriff auf die Kanäle hat.
Ob dieser Zugriff besteht, liegt außerhalb des Einflusses von Torganized Play.
Core Earth News darf außerdem die Debriefs und Berichte, an denen dein Agent teilnimmt, mit ihren Texten und der Bewertung
deines Agenten an Anthropic Ireland, Limited senden, deren KI der Redaktion hilft, Artikel zu schreiben und zu
übersetzen; Core Earth News ersetzt die Namen von Agenten durch Platzhalter, bevor es die Daten sendet.
Anthropic verarbeitet sie auch in den USA und in anderen Ländern, und ein Redakteur prüft jeden solchen Text, bevor er
veröffentlicht wird.
Die Einwilligung gilt für alle Artikel, die veröffentlicht werden, solange sie besteht.

**Was Core Earth News damit tut:** Solange deine Einwilligung besteht, übernimmt Core Earth News Name, Beschreibung,
Fraktion, Erfahrungspunkte und Porträtadresse deines Agenten und die persönlichen Debriefs und Ergebnisse deines Agenten
in seine Kopie der Daten des DCIS (siehe „Daten an andere Systeme der Torg-Plattform“).
Die Redaktion einer Fraktion wählt aus, was erscheint, und schreibt die Artikel.
Wie Core Earth News diese Kopien, die Artikel und das Schreiben und Übersetzen mit KI verarbeitet, beschreibt die
[Datenschutzerklärung von Core Earth News](https://www.core-earth-news.de/articles/data-protection) in den Abschnitten
„Daten aus dem DCIS“ und „Schreiben und Übersetzen mit KI“.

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
Die [Nutzungsbedingungen von Core Earth News](https://www.core-earth-news.de/articles/terms-of-service) verpflichten die
Redakteure, deinen Agenten auch dann nur mit deiner Einwilligung zu nennen.
Schreib uns, wenn das nicht geschieht.

**Zweck:** Nennung deines Agenten in den Berichten über die gemeinsame Kampagne.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. a DSGVO (deine Einwilligung).\
**Speicherdauer:** Die Einwilligung gilt, bis sie endet; veröffentlichte Artikel bleiben ohne feste Frist erhalten.

### Wortlaut der Erklärung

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
> Bewertung meines Agenten an Anthropic Ireland, Limited senden, deren KI der Redaktion hilft, Artikel zu schreiben und zu
> übersetzen.
> Anthropic ist ein externer Dienstleister; das Unternehmen verarbeitet die Daten in unserem Auftrag und darf seine
> Modelle nicht mit ihnen trainieren.
> Core Earth News ersetzt die Namen von Agenten durch Platzhalter, bevor es die Daten sendet; Namen in Freitexten
> bleiben stehen.
> Anthropic und seine Unterauftragsverarbeiter verarbeiten die Daten auch in den USA und in anderen Ländern, auf
> Grundlage der Standardvertragsklauseln der Europäischen Kommission.
> Ein Redakteur prüft jeden solchen Text, bevor er veröffentlicht wird.
> Die Auswertung von Wendepunkten mit KI im DCIS beruht nicht auf dieser Einwilligung; die Datenschutzerklärung des DCIS
> beschreibt sie.
>
> Ich versichere, dass ich alle nötigen Rechte an den Texten und Bildern des Agenten habe.
> Ich versichere auch, dass ich die Daten anderer Personen, die er enthält, dafür verwenden darf.
> Ich bin mindestens 16 Jahre alt.
> Mein Urheberrecht bleibt bei mir; das Nutzungsrecht richtet sich nach § 6 der Nutzungsbedingungen des DCIS.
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
assessment of my operative, to Anthropic Ireland, Limited, whose AI helps the editors to write and translate articles.
Anthropic is an external service provider; it processes the data on our behalf and may not use them to train its models.
Core Earth News replaces the names of operatives with placeholders before it sends the data; names in free text stay.
Anthropic and its subprocessors process the data also in the USA and other countries, on the basis of the standard
contractual clauses of the European Commission.
An editor checks every such text before it is published.
The evaluation of decision points by AI in the DCIS does not rest on this consent; the Privacy Policy of the DCIS
describes it.</p>
<p>I warrant that I hold all necessary rights to the texts and images of the operative.
I also warrant that I may use the data of other persons that it contains for this purpose.
I am at least 16 years old.
My copyright remains with me; the right of use follows § 6 of the Terms of Service of the DCIS.</p>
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
l’évaluation de mon agent, à Anthropic Ireland, Limited, dont l’IA aide la rédaction à écrire et à traduire des
articles.
Anthropic est un prestataire externe ; il traite les données pour notre compte et ne peut pas les utiliser pour
entraîner ses modèles.
Core Earth News remplace les noms des agents par des marqueurs avant d’envoyer les données ; les noms dans les textes
libres restent.
Anthropic et ses sous-traitants ultérieurs traitent les données aussi aux États-Unis et dans d’autres pays, sur la base
des clauses contractuelles types de la Commission européenne.
Un rédacteur vérifie chacun de ces textes avant sa publication.
L’évaluation des points de décision par IA dans le DCIS ne repose pas sur ce consentement ; la politique de
confidentialité du DCIS la décrit.</p>
<p>Je garantis que je possède tous les droits nécessaires sur les textes et les images de l’agent.
Je garantis aussi que je peux utiliser à cette fin les données d’autres personnes qu’il contient.
J’ai au moins 16 ans.
Je reste titulaire de mon droit d’auteur ; le droit d’utilisation est régi par le § 6 des conditions d’utilisation
du DCIS.</p>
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
valoración de mi operativo, a Anthropic Ireland, Limited, cuya IA ayuda a la redacción a escribir y traducir
artículos.
Anthropic es un proveedor externo; trata los datos por nuestra cuenta y no puede usarlos para entrenar sus modelos.
Core Earth News sustituye los nombres de los operativos por marcadores antes de enviar los datos; los nombres en textos
libres se mantienen.
Anthropic y sus subencargados tratan los datos también en los Estados Unidos y en otros países, sobre la base de las
cláusulas contractuales tipo de la Comisión Europea.
Un redactor revisa cada uno de estos textos antes de su publicación.
La evaluación de puntos de decisión con IA en el DCIS no se basa en este consentimiento; la política de privacidad
del DCIS la describe.</p>
<p>Garantizo que tengo todos los derechos necesarios sobre los textos y las imágenes del operativo.
Garantizo también que puedo usar para ello los datos de otras personas que contiene.
Tengo al menos 16 años.
Mis derechos de autor siguen siendo míos; el derecho de uso se rige por el § 6 de las condiciones de uso del DCIS.</p>
<p>Puedo retirar este consentimiento en el DCIS en cualquier momento con efecto para el futuro.
Los artículos publicados o enviados hasta entonces se mantienen.</p>
<p>Como prueba, el DCIS guarda las fechas y horas, la versión y el idioma de esta declaración, los identificadores de mi
perfil y del operativo, mi nombre y mi dirección de correo electrónico.</p>
</blockquote>

### Nachweis deiner Einwilligung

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

## Daten an andere Systeme der Torg-Plattform

Nach jeder Änderung eines Datenobjekts sendet das DCIS eine Nachricht (ein Ereignis) an den Nachrichtenvermittler der
Torg-Plattform, der auf denselben Servern läuft.
Andere Systeme der Torg-Plattform können diese Nachrichten empfangen und davon eine Kopie speichern.
Das DCIS sendet solche Nachrichten über Notizen an Agenten, Agenten, Missionen, die Kampagne, Entscheidungspunkte,
Briefings, Debriefs, Berichte, Schiedsverfahren, Fraktionen und deren Erfahrungspunktekonten und über Nutzerprofile.

Eine Nachricht enthält den vollständigen Zustand des Datenobjekts nach der Änderung.
Über Personen enthält sie:

* **Nutzerprofile:** nur die interne Kennung (UUID) und den Namen; bei der Löschung des Profils nur die Kennung.
* **Agenten:** die Kennung des Nutzerprofils des Eigentümers, aber nie seinen Namen; dazu Name oder Pseudonym, Kosmos,
  Fraktion, Beruf, Adresse des Porträts, Erfahrungspunkte, Freigabestufe, Geld, öffentliche Beschreibung,
  die Angabe, ob der Agent pseudonymisiert ist, und die Angabe, ob du der Nennung in Core Earth News zugestimmt hast, mit
  der Version der Erklärung.
  Interne Notizen sendet das DCIS nicht, weder zu Agenten noch zu Notizen an Agenten.
  Diese Angaben sendet das DCIS auch ohne deine Einwilligung; das empfangende System entscheidet anhand der Angabe zur
  Einwilligung, was es übernimmt.
  Nach einer Änderung der Einwilligung sendet das DCIS die Nachricht des Agenten 24 Stunden lang alle zwei Stunden erneut;
  ein Admin kann dasselbe für alle Agenten mit Einwilligung auslösen.
  Nach einer Pseudonymisierung enthält die Nachricht nur noch das Pseudonym, keine Beschreibung und kein Porträt.
* **Briefings und Berichte:** die Kennung und den Namen des Commanders, Datum, Zeitzone und Ort sowie das Team mit den
  Kennungen der Agenten, dem Status ihrer Anmeldung und den Zustimmungen zur Anmeldung; Berichte und Debriefs auch die
  persönlichen Debriefs und Ergebnisse der Agenten.
* **Schiedsverfahren:** Name, Gegenstand, Klage, Urteil, Kennungen und Namen des Judges, der Person, die das Verfahren
  begonnen hat, und der Parteien mit ihrer Rolle sowie die Kennungen der Arbitration-Sperrliste.

Eine Nachricht enthält **nie** Zugangsdaten (Passwörter, API-Keys, Tokens) und **nie** Kontaktdaten (E-Mail-Adresse,
Discord-ID), außerdem weder Aussteller und Subject deines Kontos noch deine Rollen, das Schließen deines Kontos, deine
Sperrliste, den bisherigen Eigentümer eines Agenten, die Historie einer Änderung mit dem handelnden Profil und den Texten
der Nutzer, den Nachweis einer Einwilligung oder den Grund ihres Endes.

**Wer die Nachrichten erhält:** Derzeit empfängt nur Core Earth News Nachrichten des DCIS, und zwar über Notizen an
Agenten, Missionen, Entscheidungspunkte, Berichte, Briefings, Debriefs, Agenten und die Kampagne.
Core Earth News speichert davon nur die Angaben, die ein Artikel verwenden darf: von einem Agenten Name, Beschreibung,
Fraktion, Erfahrungspunkte, Porträtadresse und die persönlichen Debriefs und Ergebnisse nur mit deiner Einwilligung; ohne
sie nur Kennung, Fraktion, Zeitpunkte und die Angaben, dass die Einwilligung fehlt und ob der Agent pseudonymisiert ist.
Die Einzelheiten beschreibt die
[Datenschutzerklärung von Core Earth News](https://www.core-earth-news.de/articles/data-protection) im Abschnitt
„Daten aus dem DCIS“.
Bevor ein weiteres System Nachrichten des DCIS empfängt, nehmen wir es in diese Datenschutzerklärung auf.

**Zweck:** Berichte über die gemeinsame Kampagne und übereinstimmende Daten in den Diensten der Torg-Plattform.\
**Rechtsgrundlage:** Art. 6 Abs. 1 lit. f DSGVO; unser berechtigtes Interesse und das der anderen Teilnehmenden liegt
darin, über die gemeinsame Kampagne zu berichten.
Die Verwendung der Daten deines Agenten in Core Earth News beruht auf deiner Einwilligung (Art. 6 Abs. 1 lit. a DSGVO).
Gegen eine Verarbeitung nach lit. f kannst du Widerspruch einlegen (siehe „Deine Rechte“).\
**Speicherdauer:** Der Nachrichtenvermittler hält eine Nachricht, bis das empfangende System sie verarbeitet hat.
Wie lange das empfangende System seine Kopie speichert, regelt seine Datenschutzerklärung.

## Benachrichtigungen

Das DCIS kann dir Benachrichtigungen per E-Mail oder als Direktnachricht in Discord senden.
Der Betreiber schaltet den Versand ein; solange er ausgeschaltet ist, versendet das DCIS nichts.

* **Anlass:** Das DCIS benachrichtigt dich über die Schiedsverfahren (Arbitrations), die dich betreffen: Du erfährst,
  dass ein Schiedsverfahren mit dir als Partei angelegt wurde, dass dir ein Schiedsverfahren als Richter zugewiesen
  wurde und dass ein Schiedsverfahren abgeschlossen wurde.
  Wenn für ein Schiedsverfahren kein Richter frei ist, benachrichtigt das DCIS die Admins.
* **Daten:** Die Nachricht enthält den Namen des Schiedsverfahrens, deine Rolle darin und einen Link zum
  Schiedsverfahren, aber weder die Klage noch das Urteil; die Einzelheiten siehst du erst nach der Anmeldung.
  Zum Zustellen liest das DCIS die E-Mail-Adresse, die Discord-ID und den bevorzugten Benachrichtigungskanal aus
  deinem Nutzerprofil.
  Es nutzt zuerst deinen bevorzugten Kanal und den anderen Kanal, wenn der bevorzugte nicht möglich ist.
  Ohne Vorgabe sendet es zuerst die Direktnachricht in Discord und nutzt die E-Mail-Adresse, wenn die
  Direktnachricht nicht möglich ist.
  Ein Nutzerprofil ohne E-Mail-Adresse und ohne Discord-ID erhält keine Nachricht.
* **Empfänger:** Für E-Mails ist das der Mail-Relay (SMTP-Server) des Betreibers der Plattform, für Direktnachrichten
  Discord (siehe „Empfänger“). Das DCIS hat dafür einen eigenen Discord-Bot, und die Direktnachricht setzt
  voraus, dass du mit dem Bot einen gemeinsamen Discord-Server hast.
* **Speicherdauer:** Das DCIS speichert weder die Nachricht noch eine Kopie.
  Eine Nachricht, deren Zustellung scheitert, wiederholt das DCIS im Arbeitsspeicher einige Male; sie geht beim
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

* **Hetzner Online GmbH** (Industriestr. 25, 91710 Gunzenhausen, Deutschland): Betrieb der Server, auf denen das DCIS
  läuft, als Auftragsverarbeiter nach Art. 28 DSGVO.
* **Discord** (Discord Inc., USA, bzw. die in der Discord-Datenschutzerklärung für deinen Wohnsitz genannte
  Gesellschaft): Discord übermittelt die Interaktionen an den Bot des DCIS, stellt dessen Antworten zu und stellt die
  Direktnachrichten des DCIS zu (siehe „Verknüpfung mit Discord“ und „Benachrichtigungen“).
  Discord ist dafür selbst verantwortlich.
  Artikel von Core Earth News, die deinen Agenten nennen, erhält Discord von Core Earth News, nicht vom DCIS, und nur mit
  deiner Einwilligung (siehe „Deine Einwilligung: dein Agent in Core Earth News“).
* **Mail-Relay des Betreibers der Plattform**: Zustellung der E-Mail-Benachrichtigungen des DCIS an die Adresse in deinem
  Nutzerprofil, als Auftragsverarbeiter nach Art. 28 DSGVO.
* **Betreiber externer Bildserver**: Wenn ein Porträt im DCIS über eine externe Adresse eingebunden ist, erhält dieser
  Server beim Anzeigen die IP-Adresse des Betrachters.
* **IAM-System von pandur.org**: führt deinen registrierten Account und meldet dich beim DCIS an.
* **Anthropic Ireland, Limited** (Irland): wertet auf Anfrage einer Orga einen Wendepunkt aus und hilft beim Schreiben
  seiner Texte, als Auftragsverarbeiter nach Art. 28 DSGVO (siehe „Schreiben mit KI bei Wendepunkten“).

Innerhalb der Torg-Plattform ist der Anmeldedienst Teil des Anmeldevorgangs, den du selbst auslöst.
Die anderen Systeme der Torg-Plattform erhalten Daten des DCIS nur, wie es der Abschnitt „Daten an andere Systeme der
Torg-Plattform“ beschreibt.
Innerhalb des DCIS sehen andere Nutzer deine Daten nur nach den Regeln, die oben beschrieben sind.
Core Earth News sendet Daten deines Agenten nur mit deiner Einwilligung an Anthropic; für die Wendepunkte im DCIS gilt
der Abschnitt „Schreiben mit KI bei Wendepunkten“.
Eine Weitergabe an andere Dritte, zu Werbezwecken oder ein Verkauf deiner Daten findet nicht statt.

## Übermittlung in Drittländer

Die Server des DCIS stehen in Deutschland und Finnland, also in der Europäischen Union.
Discord hat seinen Sitz in den USA.
Die Anfragen der Orgas gehen an Anthropic Ireland, Limited, die sie auf Grundlage der Standardvertragsklauseln auch in
den USA und in anderen Ländern verarbeitet (siehe „Schreiben mit KI bei Wendepunkten“).
Für Unternehmen, die nach dem EU-US Data Privacy Framework zertifiziert sind, besteht ein Angemessenheitsbeschluss
der Europäischen Kommission (Art. 45 DSGVO).
Soweit Discord nicht zertifiziert ist, erfolgt die Übermittlung, weil sie für die Erbringung des von dir angeforderten
Dienstes erforderlich ist (Art. 49 Abs. 1 lit. b DSGVO): Ohne Übermittlung an Discord kann der Bot nicht antworten.
Eine Direktnachricht des DCIS stellt Discord zu; die Übermittlung ist erforderlich, um dich über die Änderungen am
System und die Statusänderungen zu benachrichtigen (Art. 49 Abs. 1 lit. b DSGVO, soweit kein Angemessenheitsbeschluss
besteht).
Artikel von Core Earth News, die deinen Agenten nennen, gehen nur mit deiner Einwilligung an Discord (Art. 6 Abs. 1 lit. a
DSGVO); die Übermittlungen durch Core Earth News beschreibt dessen Datenschutzerklärung.
Eine E-Mail geht über den Mail-Relay des Betreibers der Plattform an dein E-Mail-Postfach; der Anbieter deines
Postfachs kann in einem Drittland sitzen, darauf haben wir keinen Einfluss.

## Speicherdauer im Überblick

* Sitzung: bis zur Abmeldung oder bis die Sitzung endet, mit dem Anmeldedienst nach 30 Minuten ohne Aktivität.
* Zuordnung von Token-Identitäten zu Profilen im Arbeitsspeicher: bis der Eintrag verdrängt wird oder bis zu einem
  Neustart.
* Zähler der Aufrufe des MCP-Zugangs und der Befehle des Discord-Bots: eine Minute.
* Discord-Verknüpfungscodes: höchstens zehn Minuten.
* Benachrichtigungen: keine Speicherung; eine fehlgeschlagene Zustellung wird nur im Arbeitsspeicher wiederholt.
* Nachrichten an andere Systeme im Nachrichtenvermittler: bis das empfangende System sie verarbeitet hat.
* Cookie `TORG_CONSENT`: ein Jahr.
* Cookie `TORG_LANG`: bis zum Schließen des Browsers; mit deiner Einwilligung ein Jahr.
* Cookie `TORG_TZ`: nur mit deiner Einwilligung, ein Jahr.
* Liste der letzten Meldungen im Browser: bis zum Schließen des Tabs oder bis zur Abmeldung.
* Technische Protokolle: 90 Tage.
* Anfragen an den KI-Dienst: vom DCIS nicht gespeichert; bei Anthropic höchstens 30 Tage, länger nur nach einem Verstoß
  gegen seine Nutzungsrichtlinie oder wenn das Gesetz es verlangt.
* Nutzerprofil mit seinen API-Keys, seiner Discord-ID und seiner Historie: solange das Konto besteht; Löschung drei Jahre
  nach dem Schließen.
* Einwilligung zur Nennung eines Agenten in Core Earth News: bis zum Widerruf, bis zur Zuordnung zu einem anderen
  Führungsoffizier, bis zur Löschung des Agenten oder bis zum Schließen des Kontos.
* Nachweis einer solchen Einwilligung: bis drei Jahre nach der Löschung des Nutzerprofils, gerechnet bis zum Jahresende;
  bei einem Rechtsstreit, bis ein Admin die Sperre aufhebt.
* Als gelöscht markierte Objekte: Pseudonymisierung und Löschung innerhalb von 14 Tagen, sobald sie für die Kampagne
  nicht mehr notwendig sind.
* Inhalte der gemeinsamen Kampagne: ohne feste Frist, solange die Kampagne im DCIS geführt wird; nach der Löschung
  deines Kontos ohne Verbindung zu dir.

## Pflicht zur Bereitstellung

Die Nutzung des DCIS ist freiwillig.
Ohne Anmeldung zeigt das DCIS nur die öffentlichen Daten.
Ohne Konto beim Anmeldedienst kannst du im DCIS keine Beiträge schreiben.
Die Verknüpfung mit Discord ist freiwillig; ohne sie erhältst du Benachrichtigungen nur per E-Mail.
Die Einwilligung zur Nennung deines Agenten in Core Earth News ist freiwillig; ohne sie nutzt du das DCIS genauso wie mit
ihr.

## Keine automatisierte Entscheidung und kein Profiling

Das DCIS prüft automatisch, welche Rollen du hast und ob eine Teilnahmebeschränkung besteht, und zeigt dir
dementsprechend Inhalte, Funktionen oder einen Hinweis.
Das ist keine Entscheidung mit rechtlicher Wirkung im Sinne von Art. 22 DSGVO.
Ein Profiling findet nicht statt.

## Deine Rechte

Du hast nach der DSGVO folgende Rechte:

* **Auskunft** über die zu dir verarbeiteten Daten (Art. 15 DSGVO),
* **Berichtigung** unrichtiger Daten (Art. 16 DSGVO); deinen Namen im DCIS kannst du selbst ändern,
* **Löschung** (Art. 17 DSGVO): Die API-Keys und die Discord-Verknüpfung in deinem Nutzerprofil löschst du selbst; zur
  Löschung deines Kontos siehe oben,
* **Einschränkung der Verarbeitung** (Art. 18 DSGVO),
* **Datenübertragbarkeit** (Art. 20 DSGVO),
* **Widerspruch** gegen Verarbeitungen auf Grundlage von Art. 6 Abs. 1 lit. f DSGVO aus Gründen, die sich aus deiner
  besonderen Situation ergeben (Art. 21 DSGVO),
* **Widerruf** einer Einwilligung jederzeit mit Wirkung für die Zukunft (Art. 7 Abs. 3 DSGVO); auf deiner Einwilligung
  beruht die Nennung deiner Agenten in Core Earth News.
  Du widerrufst sie selbst am Agenten im DCIS.

Für Anfragen schreib uns an info@paladins-inn.de.

Du hast außerdem das Recht, dich bei einer Datenschutz-Aufsichtsbehörde zu beschweren (Art. 77 DSGVO), insbesondere in
dem Mitgliedstaat deines Aufenthaltsorts, deines Arbeitsplatzes oder des mutmaßlichen Verstoßes.
Für uns zuständig ist:

Der Hessische Beauftragte für Datenschutz und Informationsfreiheit\
Gustav-Stresemann-Ring 1, 65189 Wiesbaden\
<https://datenschutz.hessen.de>

## Datensicherheit

Alle Verbindungen zum DCIS sowie zwischen dem DCIS, Discord und Anthropic sind per TLS verschlüsselt.
Der Bot des DCIS nimmt nur Anfragen an, die Discord signiert hat.
Das DCIS speichert Kontaktdaten nur verschlüsselt (AES-256 im GCM-Modus): E-Mail-Adressen und Discord-IDs.
Die Schlüssel dieser Verschlüsselung liegen getrennt von der Datenbank.
Von API-Keys und Discord-Verknüpfungscodes speichert das DCIS nur einen schlüsselgebundenen Prüfwert, aus dem sich der
Key oder der Code nicht zurückrechnen lässt.
Das DCIS speichert keine Passwörter.
Das DCIS prüft bei jedem Zugriff deine Rollen und deine Eigentümerschaft.

## Minderjährige

Das DCIS richtet sich nicht an Kinder.
Den Discord-Bot des DCIS dürfen nur Personen nutzen, die Discord nach den Discord-Bedingungen nutzen dürfen.
Wir verarbeiten nicht wissentlich Daten von Kindern unter 16 Jahren ohne Einwilligung der Sorgeberechtigten
(Art. 8 DSGVO).

## Änderungen dieser Datenschutzerklärung

Wir passen diese Datenschutzerklärung an, wenn sich das DCIS oder die Rechtslage ändert.
Es gilt jeweils die hier veröffentlichte Fassung; das Datum oben zeigt den Stand.
