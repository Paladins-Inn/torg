---
title: 'Privacy Policy of the Torg Codex'
id: e2f4b6a0-6c1d-4f0e-9a51-7d3c2b8a1f10
---

**Note:** This English translation is provided for convenience only. Only the German version, the [Datenschutzerklärung](/articles/data-protection?lang=de), is legally binding.

As of: 31 December 2026

This privacy policy informs you which personal data is processed when you use the **Torg Codex**, for which purposes
this happens, and which rights you have under the General Data Protection Regulation (GDPR).

The Torg Codex is a reference work for the role-playing game *Torg Eternity*.
This privacy policy applies to it with its web reader, its read interface (API), the editorial interface, its interface
for AI assistants (MCP), and the Discord bot "Torg Codex" (hereinafter "Bot").

The Torg Codex is a service of the Torg Platform (Torganized Play).
This privacy policy applies to the Torg Codex only.
The other services of the Torg Platform have their own privacy policy and their own terms of service:

* the **Delphi Council Information System (DCIS)**:
  [privacy policy](https://dcis.torganized-play.org/articles/data-protection) and
  [terms of service](https://dcis.torganized-play.org/articles/terms-of-service),
* **Core Earth News (CEN)**:
  [privacy policy](https://www.core-earth-news.de/articles/data-protection) and
  [terms of service](https://www.core-earth-news.de/articles/terms-of-service).

Discord's privacy policy applies to Discord, and DriveThruRPG's privacy policy applies to DriveThruRPG.
The [Terms of Service](/articles/terms-of-service) govern the use of the Torg Codex, and the
[imprint](/articles/imprint) names the provider.

## Controller

The controller within the meaning of Art. 4(7) GDPR is:

Kaiserpfalz EDV-Service, Paladins Inn\
Inhaber Roland T. Lichti\
Darmstädter Str. 12, 64625 Bensheim, Germany\
Email: info@paladins-inn.de

We have not appointed a data protection officer because there is no legal obligation to do so (Art. 37 GDPR,
§ 38 BDSG (German Federal Data Protection Act)).
If you have questions about data protection, please contact the address above.

## Principles

The Torg Codex is built to process as little data as possible:

* Reading is possible without signing in.
  Without signing in, the Torg Codex shows the free content.
* Credentials are stored **only encrypted**, and passwords are not stored at all.
  Your DriveThruRPG API key is stored only if you save it yourself in your user profile, and then only encrypted.
  Of the API keys of a user profile, we store only a keyed digest, never the key itself.
* If you sign in to the Torg Codex only with your DriveThruRPG API key, the Torg Codex creates **no account** for you.
  Your sign-in to the web reader and to the Bot is then held only in the working memory and the session store of our
  servers.
* If you sign in through the sign-in service, the Torg Codex creates a user profile for you.
  Your email address, your Discord ID, and, if you save it, your DriveThruRPG API key are stored encrypted in it.
* We use no cookies or tools for analysis, advertising, or tracking your behaviour.
* API keys, access tokens, the identifier of your session, and the list of your publications appear **neither in
  logs nor in metrics**.

## Hosting

The Torg Codex runs on servers of Hetzner Online GmbH, Industriestr. 25, 91710 Gunzenhausen, Germany.
Hetzner operates these servers for us as a processor under Art. 28 GDPR.
A data processing agreement with Hetzner (AV contract) dated 22 December 2026 is in place, with the technical and
organisational measures (TOM).
The servers stand in the data centres in Falkenstein (Germany) and in Finland.
The database, the session store, and the logs are located there as well.

The sign-in service, through which you sign in with a user profile to the Torg Codex and to the other services of the
Torg Platform, is the identity and access management system (IAM system, Keycloak) of pandur.org.
Your account there is a registered account (see "Sign-in Through the Sign-in Service").

## Access to the Web Pages and Interfaces

### Connection data

When you call a page or an interface of the Torg Codex, your device transmits technically necessary data, for example
your IP address, the address called, date and time, the preferred language, and the identifier of your browser.

**Purpose:** Delivering the requested content and secure operation.\
**Legal basis:** Art. 6(1)(b) GDPR, insofar as you use the Torg Codex under the Terms of Service, otherwise
Art. 6(1)(f) GDPR (secure and stable operation).\
**Storage period:** The Torg Codex does not write your IP address into its logs.
The ingress, which forwards the requests to the Torg Codex, logs IP addresses in order to fix technical faults. We
delete these logs after 90 days.
At present, we keep no persistent logs.

### Cookies and browser storage

At your first visit, the Torg Codex asks you which optional cookies it may set.
It sets none of them before your decision.
You can change or withdraw your choice at any time in the
[cookie settings](/torg/cookies?returnTo=/articles/data-protection); the link is also at the end of every page.
With a user profile, you find them there in the tab **Cookie settings**.

**Necessary cookies and browser storage** are required for the Torg Codex to work.
You cannot switch them off:

* **Data:** Session cookie with a random session identifier\
  **Purpose:** So that the server recognises your sign-in and your selection (for example the number of rows of a
  table) from page to page, and to protect forms against forged requests.
  When you only read without signing in, the Torg Codex creates no session.\
  **Storage period:** Until you sign out or until the session ends. A session with a sign-in through the sign-in service
  ends after 30 minutes without activity. A session with a sign-in with only your DriveThruRPG API key ends
  after 12 hours at the latest.

* **Data:** Cookie `TORG_CONSENT` with your decision about the optional cookies, without an identifier of you or of your
  browser\
  **Purpose:** So that the Torg Codex respects your decision and does not ask again on every page.
  The cookie applies to the Torg Codex only; the other services of the Torg Platform set their own.
  We store your decision only in your browser, not on our servers.\
  **Storage period:** One year.

* **Data:** Cookie `TORG_LANG` with the language you have selected\
  **Purpose:** Showing the Torg Codex in your language.
  The cookie is created only when you select a language yourself on our site.\
  **Storage period:** Until you close the browser; longer with your consent, see below.

* **Data:** List of the last messages of the Torg Codex in the session storage of your browser (`sessionStorage`) when
  you are signed in: at most 20 entries with title, text, time, and a link if there is one, and a check value that
  assigns the list to your sign-in.
  The Torg Codex also remembers there the IDs of the notifications that it has already shown you.\
  **Purpose:** So that you can read messages again with the bell, for example about a saved change or the loading of your
  library.
  The list stays in your browser; we do not receive it.\
  **Storage period:** Until you close the browser tab, open a page of the Torg Codex again after signing out, or
  somebody else signs in in the same tab.

**Legal basis of the necessary cookies and storage:** § 25(2) No. 2 TDDDG (German Telecommunications Digital Services
Data Protection Act) for storing and reading in the browser, because it is strictly necessary for the service you
requested; Art. 6(1)(b) GDPR for the further processing.

**Optional cookies** are set only with your consent.
You can use the Torg Codex without restriction if you do not allow them; you then see times in UTC unless your user
profile contains another time zone:

* **Data:** Cookie `TORG_LANG` with the language you have selected, beyond the end of the browser session\
  **Purpose:** So that the Torg Codex appears in your language at your next visit.
  With your consent, the cookie also remembers the language of a link that names a language and that you open.\
  **Storage period:** One year, or until you withdraw your consent.

* **Data:** Cookie `TORG_TZ` of the Torg Codex with the time zone of your browser, for example `Europe/Berlin`\
  **Purpose:** Showing dates and times in your time zone, and presetting the time zone when the Torg Codex creates a new
  user profile for you.
  The cookie applies to the Torg Codex only.\
  **Storage period:** One year, or until you withdraw your consent.

**Legal basis of the optional cookies:** your consent under § 25(1) TDDDG and Art. 6(1)(a) GDPR.
The withdrawal works for the future (Art. 7(3) GDPR).

### Technical logs and metrics

For secure operation, the servers log technical events, for example time, endpoint called, response status,
processing time, and a random trace ID.
All log lines of a session carry the same correlation ID `sessionId`.
It is a random ID that is not derived from the session identifier and cannot be used to take over your session.
It does, however, link all requests of a session and is therefore pseudonymous data.
After you sign out, the next session gets a new correlation ID.

The logs of the Torg Codex and of the Bot contain no names, usernames, Discord user IDs, API keys, access tokens, and
no list of your publications.
When a writing tool for AI assistants is called, they contain the ID of your user profile (see "Access for AI
Assistants (MCP)").

In addition, the servers record aggregated operating figures (metrics), for example the number of calls per page.
They contain no personal data.

**Legal basis:** Art. 6(1)(f) GDPR (security, error analysis, and stability of the service).\
**Storage period of the logs:** 90 days.

## Reading Without Signing In

Without signing in, you can read the free content of the Torg Codex.
Only the connection data and logs described above are created.

## Sign-in with Your DriveThruRPG API Key

In the web reader, you sign in with your DriveThruRPG API key.
Programs that use the read interface send the key with every request.
The Torg Codex transmits the key to DriveThruRPG and receives a time-limited access token in return.
With this token, it reads the list of the products you have purchased and uses it to determine which publications of
the Torg Codex are unlocked for you.

This creates the following data:

* **Data:** Access token of DriveThruRPG (without the API key), a SHA-256 fingerprint of your API key, your
  DriveThruRPG customer number, and the list of your unlocked publications, stored in your session\
  **Purpose:** So that the Torg Codex shows you the content you own without you having to sign in again on every
  page.\
  **Storage period:** Until you sign out or until the session ends, after 12 hours at the latest.

* **Data:** The product numbers of your DriveThruRPG library and your customer number, stored under the SHA-256
  fingerprint of your API key in working memory. The key cannot be calculated back from the fingerprint.\
  **Purpose:** So that the library does not have to be reloaded from DriveThruRPG at every sign-in. This cache is
  shared with the Bot.\
  **Storage period:** At most 12 hours or until the service restarts.

* **Data:** Notices about the state of the loading of your library, which the Torg Codex shows you in the browser\
  **Purpose:** Information about the progress and about errors.
  The instances of the Torg Codex exchange these notices among themselves, so that they reach you whichever instance
  answers your next request.\
  **Storage period:** Until you have seen the notice, at most one hour.

Your API key itself is not kept in the session or in a cache, is not written to a storage medium, is not logged, and
is not transmitted to any place other than DriveThruRPG.
If you sign in only with your API key, you have no user profile, and the Torg Codex stores no data about you beyond
your session and the cache described above.

**Legal basis:** Art. 6(1)(b) GDPR.

## Your User Profile in the Torg Codex

When you sign in to the Torg Codex through the sign-in service (see below) for the first time, the Torg Codex creates
a user profile for you.
This applies to every person who signs in this way, whether or not they work in the editorial team.
The user profile contains:

* the sign-in identifier (issuer and subject) of your account at the sign-in service and an internal ID (UUID),
* your username and your name, initially taken from the sign-in service,
* your email address from the sign-in service, stored encrypted (AES-256 in GCM mode),
* your Discord ID, if you link your Discord account (see "Discord Bot 'Torg Codex'"), stored encrypted; to prevent one
  Discord account from being linked to two profiles, we also store a keyed digest of the Discord ID, from which the ID
  cannot be calculated back,
* your DriveThruRPG API key, only if you save it in your profile yourself, stored encrypted,
* your time zone, your preferred notification channel (Discord or email), and the setting whether your profile is
  publicly visible,
* your roles, which come from the groups of your account at the sign-in service, and the time of the last check of
  the roles,
* the times of creation, of the last change, of a lock, and of the closing, and the history of the profile: changes of
  the roles, creation and revocation of API keys, locks, and links of a Discord account.

Only you and admins see your profile.

* **Your DriveThruRPG API key in the profile:** If you save the key, the Torg Codex uses it after each sign-in through
  the sign-in service to unlock the publications you own, exactly as at a sign-in with the key.
  For this, it transmits the key to DriveThruRPG.
  The session and the cache then contain only what is described in "Sign-in with Your DriveThruRPG API Key", never
  the key itself.
  You can delete the key from your profile at any time; it is then removed from the database.
* **API keys of your profile:** You can create API keys for programs that use the editorial interface or the interface
  for AI assistants.
  The Torg Codex shows a key only once, right after its creation.
  It stores only a prefix that names the key and a keyed digest of the key (HMAC-SHA-256), never the key itself, and
  in addition the description, the roles, the expiry, the time of the last use, and a limit of requests.
  The key cannot be calculated back from the digest.
  An API key is deleted when you revoke it or when your profile is deleted.
* **Discord link codes:** To link your Discord account, your profile shows a one-time code.
  The Torg Codex stores only a keyed digest of the code, together with the link to your profile.
  The code is valid for ten minutes; it is deleted after its use or when it has expired.
* **No passwords:** The Torg Codex stores no passwords; the sign-in service checks your credentials.
* **Editorial audit log:** If you work in the editorial team, an audit log records every saved editorial change:
  internal ID of the actor, type and ID of the changed entry, time, action, and revision.
  It contains neither names nor texts.

**Purpose:** Your account in the Torg Codex, checking your rights, unlocking the publications you own, linking the
Bot to your account, access for your programs, and the traceability of the changes to the catalogue.\
**Legal basis:** Art. 6(1)(b) GDPR; for the audit log and the history of the profile also Art. 6(1)(f) GDPR (our
interest in traceable changes and in the defence against claims).\
**Storage period:** As long as your account exists.
When you no longer need your account, or when your work in the editorial team ends, we close your account; it is then
blocked at once.
Three years after closing, we delete the profile together with its API keys, its history, and its audit log.
The deletion does not take place while a lawsuit is ongoing or expected, or if you have agreed in writing to the
retention.
The catalogue content you edited remains, but is then no longer linked to any account.

## Sign-in Through the Sign-in Service

You sign in to the Torg Codex with a user profile through the sign-in service, the IAM system (Keycloak) of
pandur.org. You hold a registered account there.
With this one account, you sign in to all services of the Torg Platform.
The sign-in service stores your account: your username, your name, your email address, your credentials, and the
groups that define your roles.

At registration, and at the next sign-in after a change of the texts, the sign-in service asks once for your acceptance
of the terms of service and your acknowledgement of the privacy policies of all services of the Torg Platform.
It links the texts of all services and stores with your account the version that you confirmed.

At sign-in, the sign-in service transmits to the Torg Codex, in a signed token:

* the issuer (the address of the sign-in service) and the subject (a permanent ID of your account),
* your username and your name,
* your email address,
* your groups and roles.

**Purpose:** Secure sign-in and checking your permissions.\
**Legal basis:** Art. 6(1)(b) GDPR.\
**Storage period:** The account at the sign-in service exists until it is deleted; you can ask us to delete it at any
time.
The Torg Codex stores the tokens themselves only in the session.

## Access for AI Assistants (MCP)

The Torg Codex offers AI assistants, for example Claude, an interface under the Model Context Protocol (MCP) at the
addresses `/mcp` and `/mcp/sso`.
An assistant can call it in the following ways:

* without signing in: it sees the free content, like a reader who has not signed in,
* with your DriveThruRPG API key: it sees the content of the publications you own; what is described in "Sign-in with
  Your DriveThruRPG API Key" applies, and no user profile is created,
* with an API key of your user profile in the header `X-API-Key`: it has the rights of the roles of your profile,
* at `/mcp/sso` with a token of the sign-in service: it has the rights of your roles.

The tools of the interface give exactly what the web reader and the other interfaces of the Torg Codex give for the
same role, with the same unlocking by ownership.
The interface creates no session and sets no cookies.
It offers no functions for API keys, the DriveThruRPG API key of a profile, Discord link codes, closing your account,
and purges.

This creates the following data:

* **Data:** A counter of your requests per minute and instance: without signing in for your IP address, with a
  DriveThruRPG API key for its fingerprint, otherwise for your user profile\
  **Purpose:** Limiting the requests, to prevent abuse and overload.\
  **Storage period:** In working memory only, one minute.

* **Data:** A log entry for every call of a writing tool, with the tool, the kind of caller, the ID of your user
  profile, and the outcome, never with the arguments of the call.
  The Torg Codex logs reading calls only at a level of detail that is not switched on in operation.\
  **Purpose:** Traceability of changes, error analysis, and defence against abuse.\
  **Storage period:** 90 days, like the other logs.

The metrics of the interface count the calls and their duration by tool, outcome, and kind of caller (without signing
in, DriveThruRPG API key, API key, or sign-in service); they contain no personal data.

You choose and run the AI assistant (for example claude.ai) yourself.
What you send to it and what it receives from our server is processed by its provider under its own responsibility and
its own terms.
We ourselves pass no data to the provider of the assistant.

**Purpose:** Using the Torg Codex through an AI assistant that you use yourself.\
**Legal basis:** Art. 6(1)(b) GDPR for the use you request; Art. 6(1)(f) GDPR for the limit of requests and the logs
(secure and stable operation, traceability of changes).\
**Storage period:** As stated for each kind of data.

## Discord Bot "Torg Codex"

This section applies to the Bot.
The Bot has **no database of its own** for Discord users.
Everything that belongs to your registration with `/codex register` is held only in the server's working memory and
disappears after 12 hours at the latest, on `/codex logout`, or when the service restarts.
Only if you link your Discord account to your user profile in the Torg Codex is your Discord ID stored, encrypted, in
your profile (see "Linking with your user profile").
Your Discord user ID, your API key, and your DriveThruRPG access tokens appear **neither in logs nor in metrics**.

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
**Storage period:** Username, server ID, and response token are not stored but used only to answer the command. For
the user ID, see the following sections.

Every interaction is signed by Discord. The Bot checks this signature and rejects requests that do not come from
Discord or are older than five minutes.

### Registration with your DriveThruRPG API key

With `/codex register` you enter your DriveThruRPG API key in a private form.
The Bot transmits the key once to DriveThruRPG and receives a time-limited access token in return.
With this token, it reads the list of the products you have purchased and uses it to determine which publications of
the Torg Codex are unlocked for you.

This creates the following data, which is held **exclusively in working memory**:

* **Data:** Mapping of your Discord user ID to your DriveThruRPG access token (without the API key), your DriveThruRPG
  customer number, and the list of your unlocked publications\
  **Purpose:** So that the Bot shows you the content you own without you having to sign in again with every
  command.\
  **Storage period:** At most 12 hours; deleted immediately on `/codex logout` or when the service restarts.

* **Data:** The product numbers of your DriveThruRPG library and your customer number, stored under a SHA-256
  fingerprint of your API key. The key cannot be calculated back from the fingerprint.\
  **Purpose:** So that the library does not have to be reloaded from DriveThruRPG at every sign-in. This cache is
  shared with the Torg Codex web reader.\
  **Storage period:** At most 12 hours or until the service restarts.

Your API key itself is neither kept in working memory nor written to a storage medium, logged, or transmitted to any
place other than DriveThruRPG.

**Legal basis:** Art. 6(1)(b) GDPR.

### Linking with your user profile

If you have a user profile in the Torg Codex, you can link your Discord account to it.
Your profile page shows a one-time code; you send `/codex link <code>` to the Bot.
The Bot then stores your Discord ID in your profile, encrypted, and deletes the code.
After that, the Bot uses your profile and the DriveThruRPG API key saved in it, if any, instead of a registration in
working memory.
You can remove the link in your profile at any time; the Discord ID is then deleted from the profile.

**Purpose:** Using the Bot with the publications you own without registering again.\
**Legal basis:** Art. 6(1)(b) GDPR.\
**Storage period:** The code for ten minutes at most; the Discord ID until you remove the link or your profile is
deleted.

### Short-lived data for protecting and speeding up the service

* **Data:** Your Discord user ID with a counter of your commands\
  **Purpose:** Limiting the number of commands per minute to a fixed amount, to prevent abuse and overload.\
  **Storage period:** One minute.

* **Data:** Your Discord user ID with the names of the entries you are allowed to read\
  **Purpose:** Fast name suggestions while you type (autocomplete).\
  **Storage period:** Two minutes; deleted immediately on `/codex logout` or a new registration.

**Legal basis:** Art. 6(1)(f) GDPR.
Our legitimate interest lies in the secure, stable, and fast operation of the service.

### Logs and metrics of the Bot

The logs of the Bot contain **no** Discord user IDs, usernames, API keys, access tokens, and no list of your
publications.
Discord sends the requests to the Bot from its own servers; your IP address does not reach us in the process.
The metrics of the Bot, for example the number of commands per command type, contain no personal data.
Otherwise, the section "Technical logs and metrics" applies; the logs are deleted after 90 days.

### Replies in server channels

If you use `/codex show` in a server channel, the Bot publishes there, for all members of the channel, the front
side of the card (name, type, cosm, values) together with a mention of who requested the entry.
Only you see the full card.
This message is stored by Discord and is visible to the members of the channel until it is deleted.
Discord's rules and the settings of the respective server apply to the storage and deletion of such messages.
If you do not want this, use the Bot in a direct message.

## Notifications

The Torg Codex can send you notifications by email or as a direct message in Discord.
The operator switches the delivery on for the Torg Codex; as long as it is off, the Torg Codex sends nothing.

* **Occasion:** The Torg Codex notifies you only if the background load of your DriveThruRPG library after a sign-in
  with the key stored in your user profile ended without your library; a sign-in with a bare DriveThruRPG key has no
  user profile and receives no message.
* **Data:** The message says only that your library was not loaded and links to the sign-in.
  To deliver the message, the Torg Codex reads the email address, the Discord ID, and the preferred notification
  channel from your user profile.
  It uses your preferred channel first and the other channel if the preferred one is not possible.
  Without a preference, it sends the direct message in Discord first and uses the email address if the direct message
  is not possible.
  A user profile without an email address and without a Discord ID receives no message.
* **Recipients:** For emails, this is the mail relay (SMTP server) of the operator of the platform; for direct
  messages, it is Discord (see "Recipients"). The Bot of the Torg Codex sends the direct message; it needs a Discord
  server that you share with the Bot.
* **Storage period:** The Torg Codex stores neither the message nor a copy.
  A message whose delivery fails is retried a few times in memory; it is lost when the service restarts.
  The logs name the notification number, the template, and the outcome, but no email address, no Discord ID, and no
  content.
  After delivery, the retention periods of your email provider or of Discord apply.
* **No tracking:** The emails contain no tracking pixels and load no images from foreign servers.
* **Opting out:** You cannot switch off the notifications for single occasions.
  If you do not want to receive them, remove the email address and the Discord ID from your user profile or write to
  the address in the section "Controller".

**Legal basis:** Art. 6(1)(b) GDPR, insofar as we inform you about changes to the system and about the loading of your
library, which you caused with your sign-in.
Art. 6(1)(f) GDPR, insofar as we need to reach you in special situations.
Our legitimate interest is to reach you even when you are not signed in.
You can object at any time to processing under point (f) (see "Your Rights").

## Events to Other Services

When the editorial team creates or changes an entry of the catalogue, the Torg Codex sends a message (an event) to the
other services of the Torg Platform; the DCIS, for example, takes over the factions and the cosms from it.
Such an event contains only what a reader who has not signed in sees of the entry, and no personal data, not even who
changed the entry.

## Recipients

Your data is transmitted to the following recipients, insofar as this is necessary for the service:

* **Hetzner Online GmbH** (Industriestr. 25, 91710 Gunzenhausen, Germany): Operation of the servers on which the Torg
  Codex runs, as a processor under Art. 28 GDPR.
* **Discord** (Discord Inc., USA, or the company named in Discord's privacy policy for your place of residence):
  Discord transmits the interactions to the Bot and delivers its replies. Discord is itself responsible for this.
  Discord also delivers the direct messages of the Torg Codex (see "Notifications").
* **Mail relay of the operator of the platform**: Delivery of the email notifications of the Torg Codex to the address in
  your user profile, as a processor under Art. 28 GDPR.
* **DriveThruRPG** (operator of the DriveThruRPG platform, USA): Recipient of your API key when you sign in to the
  Torg Codex, to the Bot, or through the interface for AI assistants, or when the Torg Codex uses the key saved in your
  user profile, and source of your library data. DriveThruRPG is itself responsible for this.
* **IAM system of pandur.org**: holds your registered account and signs you in to the Torg Codex.

Within the Torg Platform, the sign-in service is part of the sign-in that you start yourself.
Other users of the Torg Codex do not see your user profile; in the Bot, they see only what is described in "Replies in
server channels".
Your data is not passed on to other third parties, used for advertising purposes, or sold.

## Transfers to Third Countries

The servers of the Torg Codex stand in Germany and Finland, that is in the European Union.
Discord and DriveThruRPG are based in the USA.
For companies certified under the EU-US Data Privacy Framework, there is an adequacy decision of the European
Commission (Art. 45 GDPR).
Where a recipient is not certified, the transfer takes place because it is necessary for providing the service you
requested (Art. 49(1)(b) GDPR): without a transfer to Discord, the Bot cannot reply; without a transfer to
DriveThruRPG, the Torg Codex cannot read your library.
A direct message of the Torg Codex is delivered by Discord; the transfer is necessary to notify you (Art. 49(1)(b)
GDPR, where there is no adequacy decision).
An email goes through the mail relay of the operator of the platform to your mailbox; the provider of your mailbox may
be in a third country, which we cannot influence.

## Storage Periods at a Glance

* Session and sign-in in the Torg Codex: until you sign out or until the session ends; with the sign-in service after
  30 minutes without activity, with only the DriveThruRPG API key after 12 hours at the latest.
* Library in the cache and registration in the Bot: at most 12 hours.
* Notices about the loading of the library: at most one hour.
* Counter and name suggestions of the Bot: one minute and two minutes.
* Counter of the requests of AI assistants: one minute, in working memory only.
* Notifications: not stored; a failed delivery is retried in memory only.
* Cookie `TORG_CONSENT`: one year.
* Cookie `TORG_LANG`: until you close the browser; one year with your consent.
* Cookie `TORG_TZ`: only with your consent, one year.
* List of the last messages in the browser: until you close the tab or sign out.
* Technical logs: 90 days.
* User profile in the Torg Codex, with its API keys, its history, and the editorial audit log: as long as the account
  exists; deletion three years after closing.
* DriveThruRPG API key in the user profile: until you delete it or the profile is deleted.
* Discord link codes: at most ten minutes.

## Obligation to Provide Data

Using the Torg Codex is voluntary.
Without signing in, the Torg Codex shows only the free content.
If you do not provide your API key, the Torg Codex cannot unlock your purchased publications.
Saving the API key in your user profile is voluntary; without it, you enter the key when you sign in.
Without an account at the sign-in service, you have no user profile in the Torg Codex and cannot work in the editorial
team.

## No Automated Decision-Making and No Profiling

The Torg Codex automatically checks whether you own a publication and which roles you have, and accordingly shows you
content or a notice.
This is not a decision with legal effect within the meaning of Art. 22 GDPR.
No profiling takes place.

## Your Rights

Under the GDPR you have the following rights:

* **Access** to the data processed about you (Art. 15 GDPR),
* **Rectification** of inaccurate data (Art. 16 GDPR); you can change your name in the Torg Codex yourself,
* **Erasure** (Art. 17 GDPR): with `/codex logout` you delete your registration in the Bot yourself immediately, and by
  signing out you delete your session in the Torg Codex; you delete the DriveThruRPG API key, the API keys, and the
  Discord link in your user profile yourself; for the deletion of your account, see "Your User Profile in the Torg
  Codex",
* **Restriction of processing** (Art. 18 GDPR),
* **Data portability** (Art. 20 GDPR),
* **Objection** to processing based on Art. 6(1)(f) GDPR on grounds relating to your particular situation
  (Art. 21 GDPR),
* **Withdrawal** of a consent at any time with effect for the future (Art. 7(3) GDPR); in the Torg Codex, the optional
  cookies are based on your consent.
  You withdraw it yourself in the [cookie settings](/torg/cookies?returnTo=/articles/data-protection).

Because the Bot and the web reader hold data only briefly, there is often no longer any data about you at the time of
your request.
For requests, write to us at info@paladins-inn.de.

You also have the right to lodge a complaint with a data protection supervisory authority (Art. 77 GDPR), in
particular in the Member State of your residence, your place of work, or the place of the alleged infringement.
The authority responsible for us is:

Der Hessische Beauftragte für Datenschutz und Informationsfreiheit (Hessian Commissioner for Data Protection and Freedom of Information)\
Gustav-Stresemann-Ring 1, 65189 Wiesbaden\
<https://datenschutz.hessen.de>

## Data Security

All connections to the Torg Codex and between the Torg Codex, Discord, and DriveThruRPG are encrypted with TLS.
The Bot accepts only requests that Discord has signed.
The Torg Codex stores credentials and contact data only encrypted (AES-256 in GCM mode): email addresses, Discord IDs,
and the DriveThruRPG API keys saved in user profiles.
The keys of this encryption are kept apart from the database.
Of API keys and Discord link codes, the Torg Codex stores only a keyed digest, from which the key or the code cannot be
calculated back.
The Torg Codex stores no passwords.
The Torg Codex checks your roles and your ownership on every access.
Your DriveThruRPG API key is stored only if you save it in your user profile.
If you have accidentally posted your API key publicly, please generate a new key at DriveThruRPG; the old one is then
invalid.

## Minors

The Torg Codex is not aimed at children.
Only persons who are permitted to use Discord under the Discord terms may use the Bot.
We do not knowingly process data of children under 16 years of age without the consent of the persons with parental
responsibility (Art. 8 GDPR).

## Changes to This Privacy Policy

We adapt this privacy policy when the Torg Codex or the legal situation changes.
The version published here applies; the date above shows the as-of date.
