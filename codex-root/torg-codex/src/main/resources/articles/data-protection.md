---
title: 'Privacy Policy for the "Torg Codex" Discord Bot'
id: e2f4b6a0-6c1d-4f0e-9a51-7d3c2b8a1f10
---

**Note:** This English translation is provided for convenience only. Only the German version, the [Datenschutzerklärung](/articles/data-protection?lang=de), is legally binding.

As of: 13 December 2026

This privacy policy informs you which personal data is processed when you use the Discord bot "Torg Codex"
(hereinafter "Bot"), for which purposes this happens and which rights you have under the General Data Protection
Regulation (GDPR).
It applies only to the Bot.
Discord's own privacy policy applies to Discord itself, and DriveThruRPG's privacy policy applies to DriveThruRPG.

## Controller

The controller within the meaning of Art. 4(7) GDPR is:

Kaiserpfalz EDV-Service, Inhaber Roland T. Lichti\
Darmstädter Str. 12, 64625 Bensheim, Germany\
Email: rlichti@kaiserpfalz-edv.de

We have not appointed a data protection officer because there is no legal obligation to do so (Art. 37 GDPR,
§ 38 BDSG (German Federal Data Protection Act)).
If you have questions about data protection, please contact the address above.

## Principles

The Bot is built to process as little data as possible:

* Your DriveThruRPG API key is **never stored**. It is transmitted once to DriveThruRPG in order to read your
  library, and is then discarded.
* The Bot has **no database of its own** for Discord users. Everything that belongs to your registration is held only
  in the server's working memory and disappears after 12 hours at the latest, on `/codex logout`, or when the
  service restarts.
* Your Discord user ID, your API key and your DriveThruRPG access tokens appear **neither in logs nor in metrics**.

## Which data we process

### Data that Discord transmits with every command

When you use a command of the Bot (for example `/codex show`), Discord transmits a so-called interaction to our
server. It contains:

* your Discord user ID and your username,
* the ID of the server (guild), if you use the Bot in a server channel,
* the command and the options you entered (for example area, name of the entry, search text),
* a response token with which the Bot can reply to you; Discord limits its validity to 15 minutes.

**Purpose:** Answering your command.\
**Legal basis:** Art. 6(1)(b) GDPR (providing the service you requested under the
[Terms of Service](/articles/terms-of-service)).\
**Storage period:** Username, server ID and response token are not stored but used only to answer the command. For the
user ID, see the following sections.

Every interaction is signed by Discord. The Bot checks this signature and rejects requests that do not come from
Discord or are older than five minutes.

### Registration with your DriveThruRPG API key

With `/codex register` you enter your DriveThruRPG API key in a private form.
The Bot transmits the key once to DriveThruRPG and receives a time-limited access token in return.
With this token, it reads the list of the products you have purchased and uses it to determine which publications of
the Torg Codex are unlocked for you.

This creates the following data, which is held **exclusively in working memory**:

* **Data:** Mapping of your Discord user ID to your DriveThruRPG access token (without the API key), your DriveThruRPG customer number and the list of your unlocked publications\
  **Purpose:** So that the Bot shows you the content you own without you having to log in again with every command.\
  **Storage period:** At most 12 hours; deleted immediately on `/codex logout` or when the service restarts.

* **Data:** The product numbers of your DriveThruRPG library and your customer number, stored under a SHA-256 fingerprint of your API key. The key cannot be calculated back from the fingerprint.\
  **Purpose:** So that the library does not have to be reloaded from DriveThruRPG at every login. This cache is shared with the Torg Codex web reader.\
  **Storage period:** At most 12 hours or until the service restarts.

Your API key itself is neither kept in working memory nor written to a storage medium, logged, or transmitted to any
place other than DriveThruRPG.

**Legal basis:** Art. 6(1)(b) GDPR.

### Short-lived data for protecting and speeding up the service

* **Data:** Your Discord user ID with a counter of your commands\
  **Purpose:** Limiting the number of commands per minute to a fixed amount, in order to prevent abuse and overload.\
  **Storage period:** One minute.

* **Data:** Your Discord user ID with the names of the entries you are allowed to read\
  **Purpose:** Fast name suggestions while you type (autocomplete).\
  **Storage period:** Two minutes; deleted immediately on `/codex logout` or a new registration.

**Legal basis:** Art. 6(1)(f) GDPR.
Our legitimate interest lies in the secure, stable and fast operation of the service.

### Technical logs and metrics

For secure operation, the server logs technical events, for example time, endpoint called, response status,
processing time and a random trace ID.
These logs contain **no** Discord user IDs, usernames, API keys, access tokens and no list of your publications.
Discord sends the requests to the Bot from its own servers; your IP address does not reach us in the process.

In addition, the server records aggregated operating figures (metrics), for example the number of commands per
command type. They contain no personal data.

**Legal basis:** Art. 6(1)(f) GDPR (security, error analysis and stability of the service).\
**Storage period of the logs:** [enter retention period of the logs, e.g. 14 days].

## Replies in server channels

If you use `/codex show` in a server channel, the Bot publishes there, for all members of the channel, the front
side of the card (name, type, cosm, values) together with a mention of who requested the entry.
Only you see the full card.
This message is stored by Discord and is visible to the members of the channel until it is deleted.
Discord's rules and the settings of the respective server apply to the storage and deletion of such messages.
If you do not want this, use the Bot in a direct message.

## Recipients

Your data is transmitted to the following recipients, insofar as this is necessary for the service:

* **Discord** (Discord Inc., USA, or the company named in Discord's privacy policy for your place of residence):
  Discord transmits the interactions to the Bot and delivers its replies. Discord is itself responsible for this.
* **DriveThruRPG** (operator of the DriveThruRPG platform, USA): Recipient of your API key at registration and source
  of your library data. DriveThruRPG is itself responsible for this.
** **[enter hosting provider with address]*: Operation of the servers on which the Bot runs, as a processor under Art. 28 GDPR.

Your data is not passed on to other third parties, used for advertising purposes or sold.

## Transfers to third countries

Discord and DriveThruRPG are based in the USA.
For companies certified under the EU-US Data Privacy Framework, there is an adequacy decision of the European
Commission (Art. 45 GDPR).
Where a recipient is not certified, the transfer takes place because it is necessary for providing the service you
requested (Art. 49(1)(b) GDPR): Without a transfer to Discord, the Bot cannot reply; without a transfer to
DriveThruRPG, it cannot read your library.

## Obligation to provide data

Using the Bot is voluntary.
Without registration, the Bot shows only the free content of the core rulebook.
If you do not provide your API key, the Bot cannot unlock your purchased publications.

## No automated decision-making and no profiling

The Bot automatically checks whether you own a publication and, accordingly, shows you the content or a notice about
the publication required.
This is not a decision with legal effect within the meaning of Art. 22 GDPR.
No profiling takes place.

## Your rights

Under the GDPR you have the following rights:

* **Access** to the data processed about you (Art. 15 GDPR),
* **Rectification** of inaccurate data (Art. 16 GDPR),
* **Erasure** (Art. 17 GDPR): With `/codex logout` you delete your registration yourself immediately,
* **Restriction of processing** (Art. 18 GDPR),
* **Data portability** (Art. 20 GDPR),
* **Objection** to processing based on Art. 6(1)(f) GDPR on grounds relating to your particular situation
  (Art. 21 GDPR).

Because the Bot holds data only briefly in working memory, there is often no longer any data about you at the time
of your request.
For requests, write to us at rlichti@kaiserpfalz-edv.de.

You also have the right to lodge a complaint with a data protection supervisory authority (Art. 77 GDPR), in
particular in the Member State of your residence, your place of work or the place of the alleged infringement.
The authority responsible for us is:

Der Hessische Beauftragte für Datenschutz und Informationsfreiheit (Hessian Commissioner for Data Protection and Freedom of Information)\
Gustav-Stresemann-Ring 1, 65189 Wiesbaden\
<https://datenschutz.hessen.de>

## Data security

The connection between Discord and the Bot and between the Bot and DriveThruRPG is encrypted with TLS.
The Bot accepts only requests that Discord has signed.
Login data is not stored permanently.
If you have accidentally posted your API key publicly, please generate a new key at DriveThruRPG; the old one is then
invalid.

## Minors

The Bot is aimed at users who are permitted to use Discord under the Discord terms.
We do not knowingly process data of children under 16 years of age without the consent of the persons with parental
responsibility (Art. 8 GDPR).

## Changes to this privacy policy

We adapt this privacy policy when the Bot or the legal situation changes.
The version published here applies in each case; the date above shows the as-of date.
