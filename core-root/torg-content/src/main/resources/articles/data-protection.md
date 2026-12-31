---
title: 'Privacy Policy of the Torg Platform'
id: e2f4b6a0-6c1d-4f0e-9a51-7d3c2b8a1f10
---

**Note:** This English translation is provided for convenience only. Only the German version, the [Datenschutzerklärung](/articles/data-protection?lang=de), is legally binding.

As of: 31 December 2026

This privacy policy informs you which personal data is processed when you use the services of the Torg Platform,
for which purposes this happens, and which rights you have under the General Data Protection Regulation (GDPR).

It applies to all services of the Torg Platform:

* the **Torg Codex**, a reference work for the role-playing game *Torg Eternity*, with its web reader, its read
  interface (API), and the Discord bot "Torg Codex" (hereinafter "Bot"),
* the **Delphi Council Information System (DCIS)**, the management of the shared campaign with factions, operatives,
  missions, briefings, debriefs, reports, and notes to operatives,
* **Core Earth News (CEN)**, a news portal that reports on the events of the shared campaign.

We add further services, for example Torgen, to this privacy policy before they go into operation.
Discord's privacy policy applies to Discord, and DriveThruRPG's privacy policy applies to DriveThruRPG.
The [Terms of Service](/articles/terms-of-service) govern the use of the platform, and the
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

The platform is built to process as little data as possible:

* Reading is possible without signing in.
  Without signing in, the Torg Codex shows the free content and the DCIS shows the public data of the campaign.
  Core Earth News shows all released articles without signing in.
* Credentials are stored **only encrypted**, and passwords are not stored at all.
  Your DriveThruRPG API key is stored only if you save it yourself in your user profile, and then only encrypted.
  Of the API keys of a user profile, we store only a keyed digest, never the key itself.
* If you sign in to the Torg Codex only with your DriveThruRPG API key, the Torg Codex creates **no account** for you.
  Your sign-in to the web reader and to the Bot is then held only in the working memory and the session store of our
  servers.
* If you sign in through the sign-in service, the Torg Codex, the DCIS, and Core Earth News each create a user profile
  for you.
  Your email address, your Discord ID, and, if you save it, your DriveThruRPG API key are stored encrypted in it.
* Core Earth News may name your operative **only with your consent**.
  It is off until you grant it in the DCIS (see "Your consent: your operative in Core Earth News").
* We use no cookies or tools for analysis, advertising, or tracking your behaviour.
* API keys, access tokens, the identifier of your session, and the list of your publications appear **neither in
  logs nor in metrics**.

## Hosting

All services of the platform run on servers of Hetzner Online GmbH, Industriestr. 25, 91710 Gunzenhausen, Germany.
Hetzner operates these servers for us as a processor under Art. 28 GDPR.
A data processing agreement with Hetzner (AV contract) dated 22 December 2026 is in place, with the technical and
organisational measures (TOM).
The servers stand in the data centres in Falkenstein (Germany) and in Finland.
The databases, the session stores, and the logs are located there as well.

The sign-in service, through which you sign in to the DCIS, to the Torg Codex, and to Core Earth News with a user
profile, is the identity and access management system (IAM system, Keycloak) of pandur.org.
Your account there is a registered account (see "Sign-in Through the Sign-in Service").

## Access to the Web Pages and Interfaces

### Connection data

When you call a page or an interface of the platform, your device transmits technically necessary data, for example
your IP address, the address called, date and time, the preferred language, and the identifier of your browser.

**Purpose:** Delivering the requested content and secure operation.\
**Legal basis:** Art. 6(1)(b) GDPR, insofar as you use a service under the Terms of Service, otherwise Art. 6(1)(f)
GDPR (secure and stable operation).\
**Storage period:** The applications of the platform do not write your IP address into their logs.
The ingress, which forwards the requests to the applications, logs IP addresses in order to fix technical faults. We
delete these logs after 90 days.
At present, we keep no persistent logs.

### Cookies and browser storage

At your first visit, each service asks you which optional cookies it may set.
It sets none of them before your decision.
You can change or withdraw your choice at any time in the
[cookie settings](/torg/cookies?returnTo=/articles/data-protection); the link is also at the end of every page.
With a user profile, you find them there in the tab **Cookie settings**.

**Necessary cookies and browser storage** are required for the service to work.
You cannot switch them off:

* **Data:** Session cookie with a random session identifier\
  **Purpose:** So that the server recognises your sign-in and your selection (for example the faction in the DCIS or
  the number of rows of a table in the Torg Codex) from page to page, and to protect forms against forged requests.
  When you only read without signing in, the Torg Codex and Core Earth News create no session.\
  **Storage period:** Until you sign out or until the session ends. A session with a sign-in through the sign-in service
  ends after 30 minutes without activity. A session with a sign-in with only your DriveThruRPG API key ends
  after 12 hours at the latest.
  As long as the page for editing an article in Core Earth News holds unsaved text, it sends a request every ten minutes
  so that the session does not end.

* **Data:** Cookie `TORG_CONSENT` with your decision about the optional cookies, without an identifier of you or of your
  browser\
  **Purpose:** So that the service respects your decision and does not ask again on every page.
  Each service sets its own cookie.
  We store your decision only in your browser, not on our servers.\
  **Storage period:** One year.

* **Data:** Cookie `TORG_LANG` with the language you have selected\
  **Purpose:** Showing the platform in your language.
  The cookie is created only when you select a language yourself on our site.\
  **Storage period:** Until you close the browser; longer with your consent, see below.

* **Data:** List of the last messages of the Torg Codex, the DCIS, and Core Earth News in the session storage of your
  browser (`sessionStorage`) when you are signed in: at most 20 entries for each service with title, text, time, and a link
  if there is one, and a check value that assigns the list to your sign-in.
  The Torg Codex also remembers there the IDs of the notifications that it has already shown you.\
  **Purpose:** So that you can read messages again with the bell, for example about a saved change or the loading of your
  library.
  The list stays in your browser; we do not receive it.\
  **Storage period:** Until you close the browser tab, open a page of the service again after signing out, or somebody else
  signs in in the same tab.

**Legal basis of the necessary cookies and storage:** § 25(2) No. 2 TDDDG (German Telecommunications Digital Services Data Protection Act) for storing and
reading in the browser, because it is strictly necessary for the service you requested; Art. 6(1)(b) GDPR for the
further processing.

**Optional cookies** are set only with your consent.
You can use the platform without restriction if you do not allow them; you then see times in UTC unless your user
profile contains another time zone:

* **Data:** Cookie `TORG_LANG` with the language you have selected, beyond the end of the browser session\
  **Purpose:** So that the platform appears in your language at your next visit.
  With your consent, the cookie also remembers the language of a link that names a language and that you open.\
  **Storage period:** One year, or until you withdraw your consent.

* **Data:** Cookie `TORG_TZ` of the DCIS, the Torg Codex, and Core Earth News, in future also of Torgen, with the time
  zone of your browser, for example `Europe/Berlin`\
  **Purpose:** Showing dates and times in your time zone, and presetting the time zone when the service creates a new
  user profile for you.
  Each service sets its own cookie.\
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

* The logs of the Torg Codex and of the Bot contain no names, usernames, Discord user IDs, API keys, access tokens,
  and no list of your publications.
* When data changes, the logs of the DCIS contain the ID of your user profile, the IDs of the changed data objects,
  and role names, so that we can trace errors and abuse.
  If you are not signed in, they say "anonymous".
  They contain no names, usernames, email addresses, and no Discord IDs.
* When an article changes, the logs of Core Earth News contain the ID of the user profile and the ID and the state of the
  article.
  At sign-ins and changes of a user profile, they contain its ID and role names.
  For the data from the DCIS, they name only the kind, the ID, and the version of the data object; for the copy of an
  image from another website, they name the address of that website (host) and the size of the image.
  They contain no names, usernames, email addresses, and no texts of the articles.

In addition, the servers record aggregated operating figures (metrics), for example the number of calls per page.
They contain no personal data.

**Legal basis:** Art. 6(1)(f) GDPR (security, error analysis, and stability of the service).\
**Storage period of the logs:** 90 days.

## Torg Codex

### Reading without signing in

Without signing in, you can read the free content of the Torg Codex.
Only the connection data and logs described above are created.

### Sign-in with your DriveThruRPG API key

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

### Your user profile in the Torg Codex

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
  The session and the cache then contain only what is described in "Sign-in with your DriveThruRPG API key", never
  the key itself.
  You can delete the key from your profile at any time; it is then removed from the database.
* **API keys of your profile:** You can create API keys for programs that use the editorial interface.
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

You sign in to the DCIS, to the Torg Codex, and to Core Earth News with a user profile through the sign-in service, the
IAM system (Keycloak) of pandur.org. You hold a registered account there.
The sign-in service stores your account: your username, your name, your email address, your credentials, and the
groups that define your roles.

At sign-in, the sign-in service transmits to the respective service, in a signed token:

* the issuer (the address of the sign-in service) and the subject (a permanent ID of your account),
* your username and your name,
* your email address,
* your groups and roles.

**Purpose:** Secure sign-in and checking your permissions.\
**Legal basis:** Art. 6(1)(b) GDPR.\
**Storage period:** The account at the sign-in service exists until it is deleted; you can ask us to delete it at any
time.
The services store the tokens themselves only in the session.

## Delphi Council Information System (DCIS)

### Your user profile

The DCIS creates a user profile at your first sign-in to the web interface or at your first request to its interface.
It contains:

* the sign-in identifier (issuer and subject) and an internal ID (UUID),
* your username at the sign-in service,
* your name, initially taken from the sign-in service; you can change it,
* your email address from the sign-in service and, if provided, your Discord ID; the DCIS stores both encrypted
  (AES-256 in GCM mode),
* your time zone, initially taken from the cookie `TORG_TZ`, and your preferred notification channel (Discord or email),
* the setting whether your profile is publicly visible; a new profile is not publicly visible,
* your roles,
* the API keys that you create for programs: the DCIS stores only a prefix that names the key and a keyed digest of
  the key (HMAC-SHA-256), never the key itself, and in addition the description, the roles, the expiry, the time of
  the last use, and a limit of requests,
* a block list of other user profiles, which you maintain yourself,
* the times of creation, of the last change, and of a deactivation, and the history of the profile.

Who sees your profile:

* An active, publicly visible profile is visible to everyone, including visitors who have not signed in.
* You, judges, and admins see and manage every profile, including the block list.
* Only you and admins see your email address and your Discord ID.
  Only admins see the issuer and the subject.
* Orgas have no rights on the profiles of other users.

**Purpose:** Your account in the DCIS, linking your operatives and contributions to you, and checking your rights.
The email address and the Discord ID serve to contact you about your account and to send you the notifications described in the section
"Notifications".\
**Legal basis:** Art. 6(1)(b) GDPR.\
**Storage period:** As long as your account exists; for closing and deleting, see below.

### Roles and synchronisation with the sign-in service

The roles in the DCIS are handler, commander, orga, judge, and admin.
Every profile has the role handler.
The sign-in service defines the roles: at every sign-in, the DCIS takes the roles from the token.
If you lack the group `handler`, the DCIS adds it at the sign-in service at your first sign-in to the web interface.
Only admins change roles; the DCIS writes the change to the sign-in service first and to your profile afterwards.
Judges and admins can reload the roles of a profile from the sign-in service.
Every change of the roles or of the username creates an entry in the history of your profile.

**Legal basis:** Art. 6(1)(b) GDPR.

### Use of the interface

Programs can use the interface (REST API) of the DCIS with a token of the sign-in service.
At the first request, the DCIS creates your profile; later requests synchronise it like a sign-in.
So that not every request reads the database, the DCIS remembers in working memory which profile belongs to which
token identity (issuer, subject, username, name, email address, and roles).
This cache holds at most 1024 entries, removes the least recently used entry first, and is empty after a restart.

**Legal basis:** Art. 6(1)(b) GDPR.

### Data of the shared campaign

The DCIS runs the shared campaign of the Delphi Council.
Every faction is a tenant of its own: its data is separated from the data of the other factions.
Your roles, on the other hand, apply to all factions.

> **Your operative in the news?** You decide.
> Core Earth News may name an operative only if its handler has allowed it in the DCIS.
> The permission is off at the start, and you can withdraw it at any time.
> The section "Your consent: your operative in Core Earth News" gives the details.

The campaign creates the following data, which can be linked to your profile:

* **Operatives**, the player characters of the handlers: name, description, occupation, portrait, cosm, faction,
  experience points, and internal notes; the owner is the profile of the handler.
* **Briefings** of a mission: commander, date, location, and team, that is the registrations of the operatives with
  their status.
* **Debriefs** of a briefing: result, description, and results of the operatives.
* **Reports**: name, commander, date, reference to a note to operatives, result, and team.
* **Missions** and **notes to operatives**, which orgas create; as a rule they contain no data about you.
* the **personnel file** of an operative: the list of its briefings and reports; it adds no data of its own.
* the **history** of every data object: who created, changed, deleted, or restored what and when, and which entries
  users added by hand.
  An entry names your profile as its creator.
* **Portraits**: The platform stores an uploaded image together with the internal ID (UUID) of your user
  profile as its owner.
  If you give an external address instead, the browser of every viewer loads the image from that third-party server;
  that server learns the IP address of the viewer.
  We send no referrer address with it; uploading is the recommended way.

Who can see what:

* The list of operatives and their detail pages are public.
  The sitemap of the DCIS lists the detail pages of active operatives, so search engines can find and index them.
  It leaves out retired and pseudonymised operatives and the operatives of a locked or closed account.
  Only the owner, orgas, judges, and admins see the owner of an operative; only orgas and admins see the internal notes.
  In the DCIS, only you, orgas, judges, and admins see whether you consented to the naming in Core Earth News.
* Signed-in users see the briefings of published missions.
  Only orgas, judges, admins, the commander, and the handlers of registered operatives see the commander of a
  briefing.
* Reports and debriefs are not public.
  Only orgas, judges, admins, the commander, and the handlers of operatives with a confirmed registration see them.
* History entries are public, private, or secret.
  Everyone who sees the data object sees its public entries.
  Orgas, judges, admins, the creator, and the user who owns the data object see private entries.
  Only orgas, judges, and admins see secret entries.
  Only orgas, judges, admins, the user who owns the data object, and the creator see the creator of an entry.
* Only orgas, judges, and admins see the internal note of a note to operatives.

**Purpose:** Running the shared campaign, the cooperation of the participants, and a traceable story of the
campaign.\
**Legal basis:** Art. 6(1)(b) GDPR; for the history also Art. 6(1)(f) GDPR (our interest and the interest of the other
participants in a traceable and consistent campaign).

### Participation restrictions

The DCIS keeps users apart who may not share a gaming session.
The participants of a briefing or a report are its commander and the handlers of the operatives with a confirmed
registration.
A registration, an addition, a confirmation, and a new date of a briefing are refused if the profile of a handler is
locked or closed, if the block list of one participant names another one, if a judge put two participants on the
arbitration-blocklist of an active arbitration, or if the commander, a judge, or an admin blocked the handler from the
briefing.

* The DCIS stores a block from a briefing with the IDs of the briefing, of the blocked handler, and of the profile that
  blocked, and the time of the block; it deletes the block together with the briefing or the profile.
* The refusal names no reason and no other user, so nobody learns who blocked whom.
  Logs contain only the IDs of the briefing or report, of the operative, and of the acting profile.
* Only the commander of the briefing, judges, and admins see who is blocked from the briefing; they see the name of a
  blocked handler only if they may see the profile.
  The history of the briefing records each block in a private entry.

**Purpose:** A fair gaming session without users who do not want to play together or must not.\
**Legal basis:** Art. 6(1)(b) GDPR; Art. 6(1)(f) GDPR (the interest of the participants in a gaming session without
conflicts).

### Deletion mark

When you delete a briefing, a debrief, a report, or another data object other than an operative in the DCIS, it is
not removed but marked as deleted.
A marked object no longer appears in any list, detail page, or history.
Only orgas, judges, and admins can show marked objects explicitly and restore them.
A commander can see and restore their own deleted briefings and reports and the deleted debriefs of their briefings
in a narrow list without team and texts.
Only its owner, judges, and admins see a deactivated user profile.

**Purpose:** Protection against accidental deletion and keeping the campaign consistent.\
**Legal basis:** Art. 6(1)(f) GDPR.\
**Storage period:** Marked objects are pseudonymised and deleted within 14 days as soon as they are no longer
necessary for the functioning and the consistency of the campaign.
The campaign is a written history of the gaming group. Data that it needs for this purpose therefore cannot be
deleted for good; it stays pseudonymised, without a link to you.
Until then, marked objects stay stored with the mark.
You can ask for the deletion of data about you at any time (see "Your rights").

### Pseudonymisation of operatives

Deleting an operative pseudonymises the data in the operative instead of removing it:

* The name is replaced by a pseudonym of the form `pseudonym-<ID>`.
* Description and portrait are removed; an uploaded portrait is deleted.
* The operative is retired.
  Its other data, for example occupation, cosm, faction, and experience points, and its history remain.
* The operative stays assigned to your user profile.
  You can reactivate it and give it a new name and a new description.
  This does not restore the deleted data.
* Your consent to the naming of the operative in Core Earth News ends; it stays off after a reactivation as well.
* The entries of its history remain.
  We replace texts that you wrote there yourself with `Removed at the deletion of the operative`; the time and the
  creator of these entries stay.
  Entries of others stay unchanged.
  If one of them still names the old name, we remove this information at your request.

As long as the assignment exists, the data of a deleted operative is personal data about you as well.
Only you, orgas, judges, and admins see the assignment; everybody else sees only the pseudonym.
If you want the assignment removed too, have your account deleted (see "Closing and deleting your account").

Orgas, judges, and admins can assign an operative to another handler, also a deleted one.
You then have no rights on it any more.

* The history of the operative records the IDs (UUIDs) of the user profiles of the former and the new owner.
  Only orgas, judges, admins, and the present owner see this entry.
* The new owner sees the public entries from before the assignment, but neither the private entries nor who wrote the
  entries, except for entries that they wrote themselves.
  Of the private entries, they also see those about the beginning and the end of the consents, without their creator.
* After the assignment, you see only the public entries and the private entries that you wrote.
* The histories of both user profiles get an entry with the ID of the operative.
* A portrait that you uploaded belongs to the new owner afterwards.
* Your consent to the naming of the operative in Core Earth News ends.
  The new owner decides anew.

Briefings and reports name an operative only by its ID.
After the pseudonymisation, the pseudonym appears there and in the personnel file.
Retired operatives stay readable for everyone, because players look up the operatives of their campaign; a deleted
operative shows only its pseudonym and its other data.

**Purpose:** Removing the name, the description, and the portrait at your request while keeping the campaign consistent;
for the assignment to another handler, continuing the operative and being able to trace the change.\
**Legal basis:** Art. 6(1)(f) GDPR.\
**Storage period:** The assignment remains until the operative is assigned to somebody else or your account is deleted.
The IDs of former owners in the history remain without a fixed time limit; after the deletion of the account they no
longer lead to a user profile.

### Closing and deleting your account

**Closing:** You can deactivate your user profile yourself at any time; this closes your account.
It is then blocked at once: only you, judges, and admins still see it.
Your roles and your contributions stay unchanged, and you can restore the profile.
Your consents to the naming of your operatives in Core Earth News end with the closing, and they stay off if the account is
opened again.
Articles that are already released remain.

**Deleting:** Three years after the closing, a daily process automatically deletes the profile and its personal data.
The deletion does not take place while a lawsuit is ongoing or expected, or if you have agreed in writing to the
retention.
You can ask us to delete your account at any time.

When your account is deleted, we

* delete your user profile: your name, your username, your sign-in identifier, your email address, your Discord ID, your
  settings, your API keys, your block list, and the history of the profile,
* remove the link of your operatives, briefings, debriefs, reports, and history entries to your profile; these
  contributions then belong to the organisation of the campaign, and your name no longer appears with them,
* pseudonymise all your operatives, including those already deleted, and remove their assignment to you,
* delete the portraits of your operatives that you uploaded, unless another data object uses them.
  A portrait that went to another handler together with an operative stays with this operative,
* keep all other images that you uploaded, for example title images of missions and reports, but remove the ID of your
  profile from them, so that they no longer have an owner,
* remove the creator from the history entries that you wrote and replace their text with `Removed by pseudonymization`,
  also for operatives that belong to somebody else by now.
  Entries about the beginning and the end of a consent lose only their creator; their text contains no data about you.

**One exception:** If you consented to the naming of an operative in Core Earth News, the evidence of this consent stays
stored for three years beyond the deletion, counted to the end of the year (see "Evidence of your consent").

The other content of the campaign remains: the participation of operatives in missions, briefings, debriefs, reports,
results, and history.
Without it, the story of the campaign and the contributions of the other participants would have gaps and
contradictions.
After the deletion, this content is no longer linked to any account.
If a free text that you wrote contains your name or other data about you, we remove this information at your request.
If you want the names, descriptions, and portraits of your operatives removed earlier, delete the operatives before you
close your account; their assignment to you ends only when the account is deleted.
The Terms of Service govern the rights in your contributions.

**Legal basis:** For keeping the content of the campaign, Art. 6(1)(f) GDPR.
Our legitimate interest and that of the other participants lies in a complete and consistent shared campaign.
For keeping data because of a lawsuit, Art. 17(3)(e) GDPR.

## Core Earth News (CEN)

### Your consent: your operative in Core Earth News

> **In short:** Core Earth News may name your operative only if you allow it.
> Without your permission, it publishes no article about it.
> You can withdraw the permission at any time.
> Articles that are released by then remain.

**What you allow:** Core Earth News may name your operative in all articles about the campaign, for example in an article
about it, about a mission, about a report, or about a note to operatives.
All readers see the released articles, even without an account.
Core Earth News may publish these articles in full on its website and on Discord.
Torganized Play can change or withdraw articles on Discord only as long as it has access to the channels.
Whether this access exists is outside the influence of Torganized Play.
The consent covers all articles that are published while it exists.

**How you consent:**

* You switch the consent on in the DCIS on the page of your operative, for each operative separately.
  For every operative, it is off at the start, also for operatives that have existed for some time.
* At the same time, you confirm the declaration below.
  In it, you warrant that you hold all necessary rights to texts, images, and data of other persons, and you state that
  you are at least 16 years old.
  Without this declaration, there is no consent.
* Only you as the handler of the operative can consent.
  Nobody can do this for you, not even an admin.
* The consent is voluntary.
  It always covers the website and Discord; there is no consent for the website only.
  If you do not want Discord to receive the data of your operative, do not give it.

**How you withdraw:**

* You switch the consent off again in the DCIS, at any time and without a reason.
  You can also write to us at info@paladins-inn.de; an admin then switches it off at your request.
* The withdrawal works for the future (Art. 7(3) GDPR).
  The processing until the withdrawal remains lawful.
* Core Earth News deletes the draft about your operative if nobody has edited it yet.
  Without your consent, the editors can no longer release an edited article about it or with a link to it.
* **Released articles remain.**
  The editors get a notice and can change or withdraw them.

**When the consent ends by itself:** when your operative is assigned to another handler, when you or an authorised person
deletes it, and when your account is closed or deleted.
It is off after a reactivation of the operative or of your account as well.
Retiring the operative does not end it.

**What Core Earth News does not recognise:** Core Earth News does not recognise a name that an editor writes into a text
without a link.
The [Terms of Service](/articles/terms-of-service) oblige the editors to name your operative only with your consent in this
case as well.
Write to us if this does not happen.

**Purpose:** Naming your operative in the reports on the shared campaign.\
**Legal basis:** Art. 6(1)(a) GDPR (your consent).\
**Storage period:** The consent is valid until it ends; released articles remain without a fixed time limit.

#### Wording of the declaration

Version 2026-12-31.
The DCIS shows you the declaration in your language; all versions in the four languages have the same content.
If we change the text, it gets a new version.
Your consent then keeps the version and the content that you confirmed.
A consent to version 2026-12-28 stays valid for its content, but it does not cover the publication on Discord.
A consent to version 2026-12-28 or 2026-12-29 stays valid for the naming, also for the copies to the other systems of
Torganized Play, but it does not cover the processing by the AI service of Anthropic.

English:

> I consent to Core Earth News naming my operative in its articles about the campaign: with name, description,
> faction, and experience points, and with a link to its page in the DCIS.
> This applies to all articles that are published while this consent exists, whatever they are about.
> Everybody can read these articles on the internet.
> Core Earth News may publish these articles in full on its website and on Discord, and it may send them in full to the
> other systems of Torganized Play.
> Torganized Play can change or withdraw articles on Discord only as long as it has access to the channels.
> Whether this access exists is outside the influence of Torganized Play.
> Core Earth News may also send the debriefs and reports in which my operative takes part, with their texts and the
> assessment of my operative, to Anthropic PBC in the USA, whose AI helps the editors to write and translate articles.
> An editor checks every such text before it is published.
>
> I warrant that I hold all necessary rights to the texts and images of the operative.
> I also warrant that I may use the data of other persons that it contains for this purpose.
> I am at least 16 years old.
>
> I can withdraw this consent in the DCIS at any time with effect for the future.
> Articles that are published or sent by then remain.
>
> As evidence, the DCIS stores the times, the version and the language of this declaration, the IDs of my profile and
> of the operative, my name, and my email address.

German:

<blockquote lang="de">
<p>Ich willige ein, dass Core Earth News meinen Agenten in seinen Artikeln über die Kampagne nennt: mit Name,
Beschreibung, Fraktion und Erfahrungspunkten und mit einem Link auf seine Seite im DCIS.
Das gilt für alle Artikel, die veröffentlicht werden, solange diese Einwilligung besteht, gleich wovon sie handeln.
Alle Menschen können diese Artikel im Internet lesen.
Core Earth News darf diese Artikel vollständig auf seiner Webseite und auf Discord veröffentlichen und sie vollständig an
die anderen Systeme von Torganized Play senden.
Torganized Play kann Artikel auf Discord nur ändern oder zurückziehen, solange es Zugriff auf die Kanäle hat.
Ob dieser Zugriff besteht, liegt außerhalb des Einflusses von Torganized Play.
Core Earth News darf außerdem die Debriefs und Reports, an denen mein Agent teilnimmt, mit ihren Texten und der
Bewertung meines Agenten an Anthropic PBC in den USA senden, deren KI der Redaktion hilft, Artikel zu schreiben und zu
übersetzen.
Ein Redakteur prüft jeden solchen Text, bevor er veröffentlicht wird.</p>
<p>Ich versichere, dass ich alle nötigen Rechte an den Texten und Bildern des Agenten habe.
Ich versichere auch, dass ich die Daten anderer Personen, die er enthält, dafür verwenden darf.
Ich bin mindestens 16 Jahre alt.</p>
<p>Ich kann diese Einwilligung jederzeit im DCIS für die Zukunft widerrufen.
Artikel, die bis dahin veröffentlicht oder gesendet sind, bleiben bestehen.</p>
<p>Das DCIS speichert als Nachweis die Zeitpunkte, die Version und die Sprache dieser Erklärung, die Kennungen meines
Profils und des Agenten, meinen Namen und meine E-Mail-Adresse.</p>
</blockquote>

French:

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

Spanish:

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

#### Evidence of your consent

The beginning and the end of every consent are recorded in the history of the operative.
Only orgas, judges, admins, the present handler of the operative, and the creator of the entry see these entries; after an
assignment, the new handler also sees the older ones of these entries, but not who created them.

In addition, the DCIS stores an evidence of every consent: the times of the beginning and the end, the internal IDs (UUIDs)
of your user profile and of the operative, the version and the language of the declaration, and your name and your email
address at the time of the consent.
The email address is stored encrypted.
If your user profile has no email address, you can consent anyway; the evidence then holds none.
Only admins see the evidence.

**The evidence remains even when your user profile is deleted.**
We delete all other data of your profile as described.
If you never consented, there is no evidence.

**Purpose:** Clarifying who allowed the naming of an operative and when, for example in case of a dispute or misuse.\
**Legal basis:** Art. 6(1)(f) GDPR.
Our legitimate interest is the secure operation of the service.
In addition, we have to be able to prove a consent (Art. 7(1) GDPR).\
**Storage period:** Three years after the deletion of your user profile, counted to the end of the calendar year; the DCIS
then deletes the evidence automatically.
Example: if your profile is deleted on 15 March 2030, the evidence stays stored until 31 December 2033.
In a legal dispute, an admin can hold the deletion of an evidence until the hold is lifted.

### Reading without signing in

All pages for readers are accessible without an account and without signing in.
This creates only the connection data, the cookies for the language and the time zone, and the logs described above.
Only editors and administrators need an account.

### Your user profile in Core Earth News

When you sign in to Core Earth News through the sign-in service for the first time, Core Earth News creates a user
profile for you.
This applies to every person who signs in this way, even without a role as editor or administrator.
The user profile contains:

* the sign-in identifier (issuer and subject) of your account at the sign-in service and an internal ID (UUID),
* your username and your name, initially taken from the sign-in service; you can change your name,
* your email address from the sign-in service, stored encrypted (AES-256 in GCM mode),
* your time zone, initially taken from the cookie `TORG_TZ`,
* your roles, which come from the groups of your account at the sign-in service: administrator, editor of all factions, or
  editor of one faction, and the time of the last check of the roles,
* the times of creation, of the last change, of a lock, and of closing, and the history of the profile with the changes
  of the roles and of the username.

On your profile page, you see and change your data, and you can close your account.
Only you and administrators see your profile.
Core Earth News creates no API keys, stores no Discord ID and no DriveThruRPG API key, and sends no notifications.

The following further data is linked to you:

* **Images:** For every image that you upload or have copied from another website, Core Earth News stores the
  internal ID (UUID) of your user profile as the owner.
  Readers do not see it.
* **System information:** A system information message stores the name of the administrator who wrote it last.
  Only administrators see the name.
  <!-- CEN begin (ADR-071, AI assistance and authors; moves to the legal texts of CEN, package 7b) -->
* **Articles:** An article stores its authors: the internal ID (UUID) of your user profile and your name, if you saved a
  change of it as an editor. Readers of a released article see the names of its authors, and the copies of the
  released articles to the other systems of Torganized Play carry them, but never the ID of your profile.
  <!-- CEN end -->

**Purpose:** Your account in Core Earth News and checking your rights as editor and administrator.\
**Legal basis:** Art. 6(1)(b) GDPR.\
**Storage period:** As long as your account exists.
After the closing, your account is locked immediately.
Three years after the closing, a daily process deletes the profile together with its history.
The deletion does not take place as long as a legal dispute is ongoing or expected, or you have agreed to the retention
in writing.
Before it deletes the profile, Core Earth News replaces the ID of your profile at the images with `[deleted]`.
The images and the articles remain.
<!-- CEN begin (ADR-071, AI assistance and authors; moves to the legal texts of CEN, package 7b) -->
Your name as the author of an article remains with the article as well; only the ID of your profile is removed from it.
An author name is part of the published work, so Core Earth News keeps it without a fixed time limit (Art. 6(1)(f) GDPR:
our interest and that of the readers in the naming of the authors of the reports; Art. 17(3)(a) GDPR). You can object
to this (see "Your Rights").
<!-- CEN end -->
The name in a system information message remains as well.

### Data from the DCIS

Core Earth News automatically receives messages from the DCIS about new, changed, and deleted notes to operatives,
missions, decision points, reports, briefings, and operatives, and stores a copy of them.
The copy contains only the data that an article may use:

* of all data objects: ID, factions, and times,
* where present: name, description, result of a report, and the address or ID of the image in the DCIS,
* of **operatives with your consent**: name, description, experience points, faction, and the address of the portrait,
* of **operatives without your consent**: only ID, faction, times, and the technical information that the consent is missing
  and whether the operative is pseudonymised.

<!-- CEN begin (ADR-071, AI assistance and authors; moves to the legal texts of CEN, package 7b) -->
Core Earth News also receives the debriefs of the briefings. Of a debrief, the copy contains the name of the mission, the
description, and the outcome. Of the confirmed members of the team of a debrief or report, it contains the ID of the
operative, the personal debrief, and the personal outcome, but **only for operatives with your consent**; without it,
nothing about the operative is stored, and the end of the consent deletes these entries.

Core Earth News does not take over who owns an operative, nor any commanders, registrations, locations, and internal
notes.
<!-- CEN end -->

The copies become drafts of articles.
The editors of a faction choose what appears and write the articles.
Readers see only released articles and, in the ticker, the names of notes to operatives, missions, and decision points
that the DCIS shows publicly.
If you have consented, a released article can name your operative with its name, description, and experience points.
Only editors see drafts and copies.
When editors search for a link, they see the names of the data objects of their factions and of the public data objects of
all factions, but operatives only with a consent.

When you delete your operative in the DCIS (see "Pseudonymisation of operatives"), Core Earth News removes the name, the
description, the experience points, and the address of the portrait from its copy.
The copy then holds no name at all, not even the pseudonym.
Core Earth News deletes a draft that nobody has edited yet.
Core Earth News does not change edited, released, and withdrawn articles itself: the editors get the notice that the data
of a person was removed, and they check the text.
If an article still contains data about you, you can ask for the deletion of this data (see "Your Rights").

**Purpose:** Reports on the shared campaign.\
**Legal basis for operatives:** Art. 6(1)(a) GDPR (your consent, see "Your consent: your operative in Core Earth News").
That Core Earth News stores the absence of a consent is based on Art. 6(1)(f) GDPR: only in this way can it respect your
decision.\
**Legal basis for all other contributions** (missions, reports, notes to operatives, decision points, and briefings):
Art. 6(1)(b) GDPR in conjunction with the right of use under § 6 of the [Terms of Service](/articles/terms-of-service),
otherwise Art. 6(1)(f) GDPR.
Our legitimate interest and that of the other participants lies in reporting on the shared campaign.
You can object to processing under point (f) (see "Your Rights").\
**Storage period:** A draft that nobody edits is deleted 30 days after its last change; drafts about decision points
remain without a fixed time limit.
A copy without an article is deleted 90 days after the last message of the DCIS.
The copy of an operative stays, however, while an article links to the operative or its consent exists.
Edited, released, and withdrawn articles remain with their copy without a fixed time limit.
When your consent for an operative ends, the unedited draft about it and its data in the copy are deleted as soon as Core
Earth News processes the message of the DCIS.

<!-- CEN begin (ADR-071, AI assistance and authors; moves to the legal texts of CEN, package 7b) -->
### Writing and translating with AI

Editors can let an AI service write an English article from the copy of a DCIS data object, or translate a text of an
article into another language.
The AI service is provided by **Anthropic, PBC** (548 Market Street, PMB 90375, San Francisco, CA 94104, USA).
Only a button of an editor starts a request; Core Earth News never sends data on its own.

* **What goes to Anthropic:** to write, the fields of the copy that an article may use: kind, faction, name,
  description, outcome, Core Earth Date, and the date of the game; for a debrief or report also the personal debriefs and
  outcomes of the confirmed members of the team; for an operative its description and experience points. To translate,
  the text of the field to translate, also an unsaved one.
* **Operatives:** data of an operative goes to Anthropic only with your consent to the version `2026-12-31` or a later
  version of the declaration (see "Wording of the declaration"). An earlier consent covers the naming only. Operatives
  appear in the request only as placeholders such as `{{op1}}`, never with their names or the links to their pages; the
  answer gets the links back on our server.
* **Free text:** a description or a debrief may name persons in its free text. Core Earth News cannot recognise such
  names. The editor sees beforehand which data goes to Anthropic.
* **What does not go to Anthropic:** user profiles, contact data, credentials, and the names of the editors.
* **Result:** the answer is a proposal in the form of the editor. Only an editor saves and releases it. An article with
  text written with AI shows the EU icon for AI-generated content, unless an editor who checked the text turned the
  label off.
* **Logs and metrics:** Core Earth News logs no request and no answer. It counts the requests, their duration, and the
  tokens, without content.

**Purpose:** Helping the editors to write and translate the reports on the shared campaign.\
**Legal basis:** for data of operatives, Art. 6(1)(a) GDPR (your consent); for the other contributions and the texts of
the editors, Art. 6(1)(f) GDPR (our interest in the reports in four languages with little effort).\
**Recipient and transfer:** Anthropic processes the data in the USA as our processor under Art. 28 GDPR. The transfer is
based on the EU-US Data Privacy Framework (Art. 45 GDPR) if Anthropic is certified, otherwise on the standard contractual
clauses of the European Commission (Art. 46(2)(c) GDPR).\
**Storage period:** Core Earth News stores no request and no answer. Anthropic keeps them only for the period that its
terms for the API name, at most 30 days, unless the law requires longer.
<!-- CEN end -->

### Images from other websites

Editors can take over an image from another website.
For this, our server downloads the image once and stores a copy.
The other website learns the IP address of our server, not that of the editor.
Readers receive the image from our server; their browser does not call the other website for it.

**Purpose:** Illustrating the articles on the shared campaign.\
**Legal basis:** Art. 6(1)(b) GDPR, insofar as we provide this function to you as an editor under the
[Terms of Service](/articles/terms-of-service); for data of other persons in an image, Art. 6(1)(f) GDPR (our interest in
illustrated reports).
Under § 5 of the Terms of Service, the editor is responsible for being allowed to publish an image and the data in it.\
**Objection:** If an image shows you or infringes your rights, write to us at the address in the section "Controller"; we
check it and remove it if it must not be published.
You can delete the images of an article that you may edit yourself.\
**Storage period:** As long as the article contains the image.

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
Your profile page shows a one-time code; you send `/link <code>` to the Bot.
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

The DCIS and the Torg Codex can send you notifications by email or as a direct message in Discord.
The operator switches the delivery on for each service; as long as it is off, the service sends nothing.

* **Occasion:** The DCIS notifies you about the arbitrations that concern you: you learn that an arbitration with you
  as a party was created, that an arbitration was assigned to you as judge, and that an arbitration was concluded.
  If no judge is free for an arbitration, the DCIS notifies the admins.
  The Torg Codex notifies you only if the background load of your DriveThruRPG library after a sign-in with the key
  stored in your user profile ended without your library; a sign-in with a bare DriveThruRPG key has no user profile
  and receives no message.
* **Data:** The message of the DCIS contains the name of the arbitration, your role in it, and a link to the
  arbitration, but neither the claim nor the judgment; you see the details only after signing in.
  The message of the Torg Codex says only that your library was not loaded and links to the sign-in.
  To deliver the message, the service reads the email address, the Discord ID, and the preferred notification channel
  from your user profile.
  It uses your preferred channel first and the other channel if the preferred one is not possible.
  Without a preference, it sends the direct message in Discord first and uses the email address if the direct message
  is not possible.
  A user profile without an email address and without a Discord ID receives no message.
* **Recipients:** For emails, this is the mail relay (SMTP server) of the operator of the platform; for direct
  messages, it is Discord (see "Recipients"). Each service has a Discord bot of its own for this, and the direct
  message needs a Discord server that you share with the bot.
* **Storage period:** The services store neither the message nor a copy.
  A message whose delivery fails is retried a few times in memory; it is lost when the service restarts.
  The logs name the notification number, the template, and the outcome, but no email address, no Discord ID, and no
  content.
  After delivery, the retention periods of your email provider or of Discord apply.
* **No tracking:** The emails contain no tracking pixels and load no images from foreign servers.
* **Opting out:** You cannot switch off the notifications for single occasions.
  If you do not want to receive them, remove the email address and the Discord ID from your user profile or write to
  the address in the section "Controller".

**Legal basis:** Art. 6(1)(b) GDPR, insofar as we inform you about changes to the system and transmit status changes
of your arbitrations, which you caused as a user of the DCIS or which concern you there.
Art. 6(1)(f) GDPR, insofar as we need to reach you in special situations.
Our legitimate interest is to reach you even when you are not signed in.
You can object at any time to processing under point (f) (see "Your Rights").

## Recipients

Your data is transmitted to the following recipients, insofar as this is necessary for the service:

* **Hetzner Online GmbH** (Industriestr. 25, 91710 Gunzenhausen, Germany): Operation of the servers on which all
  services of the platform run, as a processor under Art. 28 GDPR.
* **Discord** (Discord Inc., USA, or the company named in Discord's privacy policy for your place of residence):
  Discord transmits the interactions to the Bot and delivers its replies. Discord is itself responsible for this.
  Discord also delivers the direct messages of the DCIS (see "Notifications").
  When Core Earth News publishes an article on Discord, Discord receives the full article with its images.
  If the article names your operative, this includes the data of the operative: name, description, faction, experience
  points, and the link to its page in the DCIS.
  This happens only with your consent (see "Your consent: your operative in Core Earth News").
* **Mail relay of the operator of the platform**: Delivery of the email notifications of the DCIS to the address in your
  user profile, as a processor under Art. 28 GDPR.
* **DriveThruRPG** (operator of the DriveThruRPG platform, USA): Recipient of your API key when you sign in to the
  Torg Codex or the Bot, or when the Torg Codex uses the key saved in your user profile, and source of your library
  data. DriveThruRPG is itself responsible for this.
* **Operators of external image servers**: If a portrait in the DCIS is embedded through an external address, that
  server receives the IP address of the viewer when the portrait is shown.

* **IAM system of pandur.org**: holds your registered accounts and signs you in to the platform.
  <!-- CEN begin (ADR-071, AI assistance and authors; moves to the legal texts of CEN, package 7b) -->
* **Anthropic, PBC** (USA): writes and translates texts of Core Earth News at the request of an editor, as a processor
  under Art. 28 GDPR (see "Writing and translating with AI").
  <!-- CEN end -->

Within the platform, the sign-in service is part of the sign-in that you start yourself.
Within the platform, other users see your data only under the rules described above for the DCIS and for Core Earth
News.
Your data is not passed on to other third parties, used for advertising purposes, or sold.

## Transfers to Third Countries

The servers of the platform stand in Germany and Finland, that is in the European Union.
Discord and DriveThruRPG are based in the USA.
For companies certified under the EU-US Data Privacy Framework, there is an adequacy decision of the European
Commission (Art. 45 GDPR).
Where a recipient is not certified, the transfer takes place because it is necessary for providing the service you
requested (Art. 49(1)(b) GDPR): without a transfer to Discord, the Bot cannot reply; without a transfer to
DriveThruRPG, the Torg Codex cannot read your library.
A direct message of the DCIS is delivered by Discord; the transfer is necessary to notify you about the changes to the
system and the status changes (Art. 49(1)(b) GDPR, where there is no adequacy decision).
Articles of Core Earth News that name your operative go to Discord only with your consent (Art. 6(1)(a) GDPR).
<!-- CEN begin (ADR-071, AI assistance and authors; moves to the legal texts of CEN, package 7b) -->
Anthropic is based in the USA; the requests of the editors of Core Earth News go to Anthropic on the basis of the EU-US
Data Privacy Framework or of the standard contractual clauses (see "Writing and translating with AI").
<!-- CEN end -->
An email goes through the mail relay of the operator of the platform to your mailbox; the provider of your mailbox may
be in a third country, which we cannot influence.

## Storage Periods at a Glance

* Session and sign-in in the Torg Codex: until you sign out or until the session ends; with the sign-in service after
  30 minutes without activity, with only the DriveThruRPG API key after 12 hours at the latest.
* Library in the cache and registration in the Bot: at most 12 hours.
* Notices about the loading of the library: at most one hour.
* Counter and name suggestions of the Bot: one minute and two minutes.
* Notifications of the DCIS: not stored; a failed delivery is retried in memory only.
* Cookie `TORG_CONSENT`: one year.
* Cookie `TORG_LANG`: until you close the browser; one year with your consent.
* Cookie `TORG_TZ`: only with your consent, one year.
* List of the last messages in the browser: until you close the tab or sign out.
* Technical logs: 90 days.
* User profile in the Torg Codex, with its API keys, its history, and the editorial audit log: as long as the account
  exists; deletion three years after closing.
* DriveThruRPG API key in the user profile: until you delete it or the profile is deleted.
* Discord link codes: at most ten minutes.
* User profile in the DCIS with its API keys and its history: as long as the account exists; deletion three years after
  closing.
* Consent to the naming of an operative in Core Earth News: until the withdrawal, the assignment to another handler, the
  deletion of the operative, or the closing of the account.
* Evidence of such a consent: until three years after the deletion of the user profile, counted to the end of the year; in
  a legal dispute until an admin lifts the hold.
* User profile in Core Earth News with its history: as long as the account exists; deletion three years after closing.
* Drafts in Core Earth News that nobody edits: 30 days after the last change; drafts about decision points without a fixed
  time limit.
* Copies of the DCIS data in Core Earth News without an article: 90 days after the last message of the DCIS; the copy of
  an operative stays while an article links to the operative or its consent exists.
* Edited articles, their images, and the system information in Core Earth News: without a fixed time limit.
  <!-- CEN begin (ADR-071, AI assistance and authors; moves to the legal texts of CEN, package 7b) -->
* Names of the authors of the articles in Core Earth News: without a fixed time limit, also after the deletion of the user
  profile.
* Requests to the AI service of Core Earth News: not stored by Core Earth News; at Anthropic at most 30 days.
  <!-- CEN end -->
* Objects marked as deleted: pseudonymisation and deletion within 14 days as soon as the campaign no longer needs
  them.
* Content of the shared campaign: without a fixed time limit, as long as the campaign is run on the platform; after
  the deletion of your account without a link to you.

## Obligation to Provide Data

Using the platform is voluntary.
Without signing in, the Torg Codex shows only the free content and the DCIS only the public data.
If you do not provide your API key, the Torg Codex cannot unlock your purchased publications.
Saving the API key in your user profile is voluntary; without it, you enter the key when you sign in.
Without an account at the sign-in service, you cannot write contributions in the DCIS.
You can read Core Earth News without an account; you need one only for the editorial work and the administration.
The consent to the naming of your operative in Core Earth News is voluntary; without it, you use the DCIS just as with it.

## No Automated Decision-Making and No Profiling

The platform automatically checks whether you own a publication and which roles you have, and accordingly shows you
content or a notice.
This is not a decision with legal effect within the meaning of Art. 22 GDPR.
No profiling takes place.

## Your Rights

Under the GDPR you have the following rights:

* **Access** to the data processed about you (Art. 15 GDPR),
* **Rectification** of inaccurate data (Art. 16 GDPR); you can change your name in the DCIS, in the Torg Codex, and in Core
  Earth News yourself,
* **Erasure** (Art. 17 GDPR): with `/codex logout` you delete your registration in the Bot yourself immediately, and by
  signing out you delete your session in the Torg Codex; you delete the DriveThruRPG API key, the API keys, and the
  Discord link in your user profile yourself; for the deletion of your account, see above,
* **Restriction of processing** (Art. 18 GDPR),
* **Data portability** (Art. 20 GDPR),
* **Objection** to processing based on Art. 6(1)(f) GDPR on grounds relating to your particular situation
  (Art. 21 GDPR),
* **Withdrawal** of a consent at any time with effect for the future (Art. 7(3) GDPR); the naming of your operatives in Core
  Earth News is based on your consent.
  You withdraw it yourself at the operative in the DCIS.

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

All connections to the platform and between the platform, Discord, and DriveThruRPG are encrypted with TLS.
The Bot accepts only requests that Discord has signed.
The services store credentials and contact data only encrypted (AES-256 in GCM mode): email addresses, Discord IDs,
and the DriveThruRPG API keys saved in user profiles.
The keys of this encryption are kept apart from the database.
Of API keys and Discord link codes, the services store only a keyed digest, from which the key or the code cannot be
calculated back.
The services store no passwords.
The services check your roles and your ownership on every access.
Your DriveThruRPG API key is stored only if you save it in your user profile.
If you have accidentally posted your API key publicly, please generate a new key at DriveThruRPG; the old one is then
invalid.

## Minors

The platform is not aimed at children.
Only persons who are permitted to use Discord under the Discord terms may use the Bot.
We do not knowingly process data of children under 16 years of age without the consent of the persons with parental
responsibility (Art. 8 GDPR).

## Changes to This Privacy Policy

We adapt this privacy policy when the platform or the legal situation changes.
The version published here applies in each case; the date above shows the as-of date.
