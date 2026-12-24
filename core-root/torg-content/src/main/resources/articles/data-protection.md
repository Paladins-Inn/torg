---
title: 'Privacy Policy of the Torg Platform'
id: e2f4b6a0-6c1d-4f0e-9a51-7d3c2b8a1f10
---

**Note:** This English translation is provided for convenience only. Only the German version, the [Datenschutzerklärung](/articles/data-protection?lang=de), is legally binding.

As of: 22 December 2026

This privacy policy informs you which personal data is processed when you use the services of the Torg Platform,
for which purposes this happens, and which rights you have under the General Data Protection Regulation (GDPR).

It applies to all services of the Torg Platform:

* the **Torg Codex**, a reference work for the role-playing game *Torg Eternity*, with its web reader, its read
  interface (API), and the Discord bot "Torg Codex" (hereinafter "Bot"),
* the **Delphi Council Information System (DCIS)**, the management of the shared campaign with factions, operatives,
  missions, briefings, debriefs, reports, and notes to operatives.

We add further services, for example Torgen, to this privacy policy before they go into operation.
Discord's privacy policy applies to Discord, and DriveThruRPG's privacy policy applies to DriveThruRPG.
The [Terms of Service](/articles/terms-of-service) govern the use of the platform, and the
[imprint](/articles/imprint) names the provider.

## Controller

The controller within the meaning of Art. 4(7) GDPR is:

Kaiserpfalz EDV-Service, Inhaber Roland T. Lichti\
Darmstädter Str. 12, 64625 Bensheim, Germany\
Email: rlichti@kaiserpfalz-edv.de

We have not appointed a data protection officer because there is no legal obligation to do so (Art. 37 GDPR,
§ 38 BDSG (German Federal Data Protection Act)).
If you have questions about data protection, please contact the address above.

## Principles

The platform is built to process as little data as possible:

* Reading is possible without signing in.
  Without signing in, the Torg Codex shows the free content and the DCIS shows the public data of the campaign.
* Your DriveThruRPG API key is **never stored**.
  It is transmitted once to DriveThruRPG to read your library, and is then discarded.
* The Torg Codex creates **no account** for readers.
  Your sign-in to the web reader and to the Bot is held only in the working memory and the session store of our
  servers.
* The DCIS needs a user profile, because you write contributions to the shared campaign there.
  Your email address and your Discord ID are stored encrypted in it.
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

The sign-in service, through which you sign in to the DCIS and to the editorial team of the Torg Codex, is the
identity and access management system (IAM system, Keycloak) of pandur.org.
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

The platform uses only cookies and browser storage that are technically required for the service:

* **Data:** Session cookie with a random session identifier\
  **Purpose:** So that the server recognises your sign-in and your selection (for example the faction in the DCIS or
  the number of rows of a table in the Torg Codex) from page to page, and to protect forms against forged requests.
  When you only read without signing in, the Torg Codex creates no session.\
  **Storage period:** Until you sign out or until the session ends, after 12 hours at the latest.

* **Data:** Cookie `TORG_LANG` with the language you have selected\
  **Purpose:** Showing the platform in your language.
  The cookie is created only when you select a language yourself.\
  **Storage period:** One year, or until you reset the selection.

* **Data:** List of the notifications of the Torg Codex shown most recently, in the session storage of your browser
  (`sessionStorage`), at most 20 entries\
  **Purpose:** So that you can read notices again, for example about the loading of your library.\
  **Storage period:** Until you close the browser tab or sign out.

**Legal basis:** § 25(2) No. 2 TDDDG (German Telecommunications Digital Services Data Protection Act) for storing and
reading in the browser, because it is strictly necessary for the service you requested; Art. 6(1)(b) GDPR for the
further processing.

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
  **Storage period:** Until you sign out or until the session ends.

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

**Legal basis:** Art. 6(1)(b) GDPR.

### Editorial accounts

This section concerns only persons who work in the editorial team of the Torg Codex.
They sign in through the sign-in service (see below).

* **Data:** The sign-in identifier (issuer and subject) of your account at the sign-in service, an internal ID (UUID),
  and a display name, initially your username at the sign-in service\
  **Purpose:** Linking your editorial work to your account.
  The display name appears only on the editorial pages.\
  **Storage period:** Until the account is deleted, see below.

* **Data:** An audit log of every saved editorial change: internal ID of the actor, type and ID of the changed entry,
  time, action, and revision. It contains neither names nor texts.\
  **Purpose:** Traceability of the changes to the catalogue.\
  **Storage period:** Together with the account.

Only the sign-in service stores your editorial roles.
When your work ends, we close your account; it is then blocked at once.
Three years after closing, we delete the account together with its audit log.
The deletion does not take place while a lawsuit is ongoing or expected, or if you have agreed in writing to the
retention.
The catalogue content you edited remains, but is then no longer linked to any account.

**Legal basis:** Art. 6(1)(b) GDPR (your work in the editorial team) and Art. 6(1)(f) GDPR (our interest in traceable
changes and in the defence against claims).

## Sign-in Through the Sign-in Service

You sign in to the DCIS and to the editorial team of the Torg Codex through the sign-in service, the IAM system
(Keycloak) of pandur.org. You hold a registered account there.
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
* the setting whether your profile is publicly visible; a new profile is not publicly visible,
* your roles,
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
* **Portraits**: The platform stores an uploaded image together with your username as its owner.
  If you give an external address instead, the browser of every viewer loads the image from that third-party server;
  that server learns the IP address of the viewer.
  We send no referrer address with it; uploading is the recommended way.

Who can see what:

* The list of operatives and their detail pages are public.
  Only the owner, orgas, and admins see the owner of an operative; only orgas and admins see the internal notes.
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

Deleting an operative pseudonymises it instead of removing it:

* The link to your profile is removed; the operative then belongs to the organisation of the campaign.
* The name is replaced by a pseudonym of the form `pseudonym-<ID>`.
* Description and portrait are removed; an uploaded portrait is deleted.
* The operative is retired.
  Its faction and its history remain.
* The entries of its history that you wrote lose their creator and get the text `Removed by pseudonymization`.

Briefings and reports name an operative only by its ID.
After the pseudonymisation, the pseudonym appears there and in the personnel file.
Retired operatives stay readable for everyone, because players look up the operatives of their campaign and the
pseudonymisation has already removed the personal data.

**Purpose:** Removing your personal data while keeping the campaign consistent.\
**Legal basis:** Art. 6(1)(f) GDPR.

### Closing and deleting your account

**Closing:** You can deactivate your user profile yourself at any time; this closes your account.
It is then blocked at once: only you, judges, and admins still see it.
Your roles and your contributions stay unchanged, and you can restore the profile.

**Deleting:** It is planned that the account and the personal data of the profile are deleted three years after
closing.
The deletion does not take place while a lawsuit is ongoing or expected, or if you have agreed in writing to the
retention.
This deletion does not yet take place automatically.
You can ask us to delete your account at any time.

When your account is deleted, we

* delete your email address, your Discord ID, your sign-in identifier, your username, and your block list,
* replace your name in the profile with a pseudonym,
* remove the link of your operatives, briefings, debriefs, reports, and history entries to your profile; these
  contributions then belong to the organisation of the campaign, and your name no longer appears with them,
* delete the images you uploaded; operatives thereby lose their uploaded portrait.

The other content of the campaign remains: the participation of operatives in missions, briefings, debriefs, reports,
results, and history.
Without it, the story of the campaign and the contributions of the other participants would have gaps and
contradictions.
After the deletion, this content is no longer linked to any account.
If a free text that you wrote contains your name or other data about you, we remove this information at your request.
If you do not want your operatives to remain, delete them before you close your account; deleting pseudonymises them,
as described above.
The Terms of Service govern the rights in your contributions.

**Legal basis:** For keeping the content of the campaign, Art. 6(1)(f) GDPR.
Our legitimate interest and that of the other participants lies in a complete and consistent shared campaign.
For keeping data because of a lawsuit, Art. 17(3)(e) GDPR.

## Discord Bot "Torg Codex"

This section applies to the Bot.
The Bot has **no database of its own** for Discord users.
Everything that belongs to your registration is held only in the server's working memory and disappears after
12 hours at the latest, on `/codex logout`, or when the service restarts.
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

The DCIS can send you notifications by email or as a direct message in Discord.
The operator switches the delivery on; as long as it is off, the DCIS sends nothing.
The Torg Codex sends no notifications by email or Discord.

* **Occasion:** The DCIS notifies you about the arbitrations that concern you: you learn that an arbitration with you
  as a party was created, that an arbitration was assigned to you as judge, and that an arbitration was concluded.
  If no judge is free for an arbitration, the DCIS notifies the admins.
* **Data:** The message contains the name of the arbitration, your role in it, and a link to the arbitration, but
  neither the claim nor the judgment; you see the details only after signing in.
  To deliver the message, the DCIS reads the email address and the Discord ID from your user profile.
  If both are stored, the DCIS sends the direct message in Discord first and uses the email address if the direct
  message is not possible.
  A user profile without an email address and without a Discord ID receives no message.
* **Recipients:** For emails, this is the mail relay (SMTP server) of the operator of the platform; for direct
  messages, it is Discord (see "Recipients"). The DCIS has a Discord bot of its own for this, and the direct message
  needs a Discord server that you share with the bot.
* **Storage period:** The DCIS stores neither the message nor a copy.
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
* **Mail relay of the operator of the platform**: Delivery of the email notifications of the DCIS to the address in your
  user profile, as a processor under Art. 28 GDPR.
* **DriveThruRPG** (operator of the DriveThruRPG platform, USA): Recipient of your API key when you sign in to the
  Torg Codex or the Bot, and source of your library data. DriveThruRPG is itself responsible for this.
* **Operators of external image servers**: If a portrait in the DCIS is embedded through an external address, that
  server receives the IP address of the viewer when the portrait is shown.

* **IAM system of pandur.org**: holds your registered accounts and signs you in to the platform.

Within the platform, the sign-in service is part of the sign-in that you start yourself.
Within the platform, other users see your data only under the rules described above for the DCIS.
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
An email goes through the mail relay of the operator of the platform to your mailbox; the provider of your mailbox may
be in a third country, which we cannot influence.

## Storage Periods at a Glance

* Session and sign-in in the Torg Codex: until you sign out or until the session ends.
* Library in the cache and registration in the Bot: at most 12 hours.
* Notices about the loading of the library: at most one hour.
* Counter and name suggestions of the Bot: one minute and two minutes.
* Notifications of the DCIS: not stored; a failed delivery is retried in memory only.
* Cookie `TORG_LANG`: one year.
* Technical logs: 90 days.
* Editorial accounts: until three years after closing.
* User profile in the DCIS: as long as the account exists; deletion three years after closing is planned.
* Objects marked as deleted: pseudonymisation and deletion within 14 days as soon as the campaign no longer needs
  them.
* Content of the shared campaign: without a fixed time limit, as long as the campaign is run on the platform; after
  the deletion of your account without a link to you.

## Obligation to Provide Data

Using the platform is voluntary.
Without signing in, the Torg Codex shows only the free content and the DCIS only the public data.
If you do not provide your API key, the Torg Codex cannot unlock your purchased publications.
Without an account at the sign-in service, you cannot write contributions in the DCIS.

## No Automated Decision-Making and No Profiling

The platform automatically checks whether you own a publication and which roles you have, and accordingly shows you
content or a notice.
This is not a decision with legal effect within the meaning of Art. 22 GDPR.
No profiling takes place.

## Your Rights

Under the GDPR you have the following rights:

* **Access** to the data processed about you (Art. 15 GDPR),
* **Rectification** of inaccurate data (Art. 16 GDPR); you can change your name in the DCIS yourself,
* **Erasure** (Art. 17 GDPR): with `/codex logout` you delete your registration in the Bot yourself immediately, and by
  signing out you delete your session in the Torg Codex; for the deletion of your account in the DCIS, see above,
* **Restriction of processing** (Art. 18 GDPR),
* **Data portability** (Art. 20 GDPR),
* **Objection** to processing based on Art. 6(1)(f) GDPR on grounds relating to your particular situation
  (Art. 21 GDPR).

Because the Bot and the web reader hold data only briefly, there is often no longer any data about you at the time of
your request.
For requests, write to us at rlichti@kaiserpfalz-edv.de.

You also have the right to lodge a complaint with a data protection supervisory authority (Art. 77 GDPR), in
particular in the Member State of your residence, your place of work, or the place of the alleged infringement.
The authority responsible for us is:

Der Hessische Beauftragte für Datenschutz und Informationsfreiheit (Hessian Commissioner for Data Protection and Freedom of Information)\
Gustav-Stresemann-Ring 1, 65189 Wiesbaden\
<https://datenschutz.hessen.de>

## Data Security

All connections to the platform and between the platform, Discord, and DriveThruRPG are encrypted with TLS.
The Bot accepts only requests that Discord has signed.
The DCIS stores email addresses and Discord IDs encrypted; the keys are kept apart from the database.
The services check your roles and your ownership on every access.
Sign-in data for DriveThruRPG is not stored permanently.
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
