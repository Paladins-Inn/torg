---
title: 'Privacy Policy of the Delphi Council Information System (DCIS)'
id: e2f4b6a0-6c1d-4f0e-9a51-7d3c2b8a1f10
---

**Note:** This English translation is provided for convenience only. Only the German version, the [Datenschutzerklärung](/articles/data-protection?lang=de), is legally binding.

As of: 1 January 2027

This privacy policy informs you which personal data is processed when you use the **Delphi Council Information
System (DCIS)**, for which purposes this happens, and which rights you have under the General Data Protection
Regulation (GDPR).
The DCIS is the management of the shared campaign with factions, operatives, missions, briefings, debriefs, reports, and
notes to operatives, with its web interface, its interface (REST API), its access for AI assistants (MCP), and its
Discord bot.

The DCIS is a service of the Torg Platform (Torganized Play).
This privacy policy applies to the DCIS only.
The other services of the Torg Platform have their own privacy policies and terms of service:

* the **Torg Codex**: [privacy policy](https://torg-codex.com/articles/data-protection) and
  [terms of service](https://torg-codex.com/articles/terms-of-service),
* **Core Earth News (CEN)**: [privacy policy](https://www.core-earth-news.de/articles/data-protection) and
  [terms of service](https://www.core-earth-news.de/articles/terms-of-service).

Discord's privacy policy applies to Discord.
The [Terms of Service](/articles/terms-of-service) govern the use of the DCIS, and the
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

The DCIS is built to process as little data as possible:

* Reading is possible without signing in.
  Without signing in, the DCIS shows the public data of the campaign.
* Credentials are stored **only encrypted**, and passwords are not stored at all.
  Of the API keys of a user profile, we store only a keyed digest, never the key itself.
* If you sign in through the sign-in service, the DCIS creates a user profile for you.
  Your email address and your Discord ID are stored encrypted in it.
* Core Earth News may name your operative **only with your consent**.
  It is off until you grant it in the DCIS (see "Your Consent: Your Operative in Core Earth News").
* We use no cookies or tools for analysis, advertising, or tracking your behaviour.
* API keys, access tokens, and the identifier of your session appear **neither in logs nor in metrics**.

## Hosting

The DCIS runs on servers of Hetzner Online GmbH, Industriestr. 25, 91710 Gunzenhausen, Germany.
Hetzner operates these servers for us as a processor under Art. 28 GDPR.
A data processing agreement with Hetzner (AV contract) dated 22 December 2026 is in place, with the technical and
organisational measures (TOM).
The servers stand in the data centres in Falkenstein (Germany) and in Finland.
The database, the session store, and the logs are located there as well.

The sign-in service, through which you sign in to the DCIS with a user profile, is the identity and access management
system (IAM system, Keycloak) of pandur.org.
Your account there is a registered account (see "Sign-in Through the Sign-in Service").

## Access to the Web Pages and Interfaces

### Connection data

When you call a page or an interface of the DCIS, your device transmits technically necessary data, for example
your IP address, the address called, date and time, the preferred language, and the identifier of your browser.

**Purpose:** Delivering the requested content and secure operation.\
**Legal basis:** Art. 6(1)(b) GDPR, insofar as you use the DCIS under the Terms of Service, otherwise Art. 6(1)(f)
GDPR (secure and stable operation).\
**Storage period:** The DCIS does not write your IP address into its logs.
The ingress, which forwards the requests to the DCIS, logs IP addresses in order to fix technical faults. We
delete these logs after 90 days.
At present, we keep no persistent logs.

### Cookies and browser storage

At your first visit, the DCIS asks you which optional cookies it may set.
It sets none of them before your decision.
You can change or withdraw your choice at any time in the
[cookie settings](/torg/cookies?returnTo=/articles/data-protection); the link is also at the end of every page.
With a user profile, you find them there in the tab **Cookie settings**.

**Necessary cookies and browser storage** are required for the DCIS to work.
You cannot switch them off:

* **Data:** Session cookie with a random session identifier\
  **Purpose:** So that the server recognises your sign-in and your selection (for example the faction) from page to
  page, and to protect forms against forged requests.\
  **Storage period:** Until you sign out or until the session ends. A session with a sign-in through the sign-in service
  ends after 30 minutes without activity.

* **Data:** Cookie `TORG_CONSENT` with your decision about the optional cookies, without an identifier of you or of your
  browser\
  **Purpose:** So that the DCIS respects your decision and does not ask again on every page.
  Each service of the Torg Platform sets its own cookie.
  We store your decision only in your browser, not on our servers.\
  **Storage period:** One year.

* **Data:** Cookie `TORG_LANG` with the language you have selected\
  **Purpose:** Showing the DCIS in your language.
  The cookie is created only when you select a language yourself on our site.\
  **Storage period:** Until you close the browser; longer with your consent, see below.

* **Data:** List of the last messages of the DCIS in the session storage of your browser (`sessionStorage`) when you are
  signed in: at most 20 entries with title, text, time, and a link if there is one, and a check value that assigns the
  list to your sign-in.\
  **Purpose:** So that you can read messages again with the bell, for example about a saved change.
  The list stays in your browser; we do not receive it.\
  **Storage period:** Until you close the browser tab, open a page of the DCIS again after signing out, or somebody else
  signs in in the same tab.

**Legal basis of the necessary cookies and storage:** § 25(2) No. 2 TDDDG (German Telecommunications Digital Services
Data Protection Act) for storing and reading in the browser, because it is strictly necessary for the service you
requested; Art. 6(1)(b) GDPR for the further processing.

**Optional cookies** are set only with your consent.
You can use the DCIS without restriction if you do not allow them; you then see times in UTC unless your user profile
contains another time zone:

* **Data:** Cookie `TORG_LANG` with the language you have selected, beyond the end of the browser session\
  **Purpose:** So that the DCIS appears in your language at your next visit.
  With your consent, the cookie also remembers the language of a link that names a language and that you open.\
  **Storage period:** One year, or until you withdraw your consent.

* **Data:** Cookie `TORG_TZ` of the DCIS with the time zone of your browser, for example `Europe/Berlin`\
  **Purpose:** Showing dates and times in your time zone, and presetting the time zone when the DCIS creates a new
  user profile for you.
  Each service of the Torg Platform sets its own cookie.\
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

When data changes, the logs of the DCIS contain the ID of your user profile, the IDs of the changed data objects, and
role names, so that we can trace errors and abuse.
If you are not signed in, they say "anonymous".
They contain no names, usernames, email addresses, and no Discord IDs.

In addition, the servers record aggregated operating figures (metrics), for example the number of calls per page.
They contain no personal data.

**Legal basis:** Art. 6(1)(f) GDPR (security, error analysis, and stability of the service).\
**Storage period of the logs:** 90 days.

## Sign-in Through the Sign-in Service

You sign in to the DCIS with a user profile through the sign-in service, the IAM system (Keycloak) of pandur.org.
You hold a registered account there.
With this one account, you sign in to all services of the Torg Platform.
The sign-in service stores your account: your username, your name, your email address, your credentials, and the
groups that define your roles.

At the registration, and at the next sign-in after a change, the sign-in service asks you once whether you accept the
terms of service of all services of the Torg Platform and have taken note of their privacy policies.
For this, it links the texts of all services and stores the version that you confirmed with your account.

At sign-in, the sign-in service transmits to the DCIS, in a signed token:

* the issuer (the address of the sign-in service) and the subject (a permanent ID of your account),
* your username and your name,
* your email address,
* your groups and roles.

**Purpose:** Secure sign-in and checking your permissions.\
**Legal basis:** Art. 6(1)(b) GDPR.\
**Storage period:** The account at the sign-in service exists until it is deleted; you can ask us to delete it at any
time.
The DCIS stores the tokens themselves only in the session.

## Delphi Council Information System (DCIS)

### Reading without signing in

Without signing in, you can read the public data of the campaign.
This creates only the connection data, cookies, and logs described above.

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
The email address and the Discord ID serve to contact you about your account and to send you the notifications described
in the section "Notifications".\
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

Programs can use the interface (REST API) of the DCIS with a token of the sign-in service or with an API key of your
user profile in the header `X-API-Key`.
At the first request with a token, the DCIS creates your profile; later requests synchronise it like a sign-in.
So that not every request reads the database, the DCIS remembers in working memory which profile belongs to which
token identity (issuer, subject, username, name, email address, and roles).
This cache holds at most 1024 entries, removes the least recently used entry first, and is empty after a restart.

**Legal basis:** Art. 6(1)(b) GDPR.

### Access for AI Assistants (MCP)

The DCIS offers AI assistants (for example Claude) access through the Model Context Protocol (MCP) at the addresses
`/mcp` and `/mcp/sso`.
Without signing in, an assistant can call the public view of the campaign there.
With an API key of your user profile in the header `X-API-Key` (at `/mcp`) or with a token of the sign-in service (only
at `/mcp/sso`), it acts with the rights of the roles of your profile.
The tools of the MCP access give exactly what the web interface and the interface show for the same role, with the same
rules of visibility.
The MCP access creates no session and sets no cookies.
It offers no functions for API keys, Discord link codes, closing your own account, and purges.

* **Data:** For calls without signing in, your IP address, otherwise the ID of your user profile, each with a counter
  of the calls\
  **Purpose:** Limiting the calls per minute and per instance of the DCIS, to prevent abuse and overload.\
  **Storage period:** Only in working memory, one minute.

* **Data:** Metrics with the number and the duration of the calls by tool, outcome, and kind of caller (anonymous, API
  key, sign-in)\
  **Purpose:** Operation and error analysis.
  The metrics contain no personal data.

* **Data:** A log entry for every call of a writing tool, with the tool, the kind of caller, the ID of the user profile,
  and the outcome, never with the arguments of the call.
  The DCIS logs reading calls only at the level "debug", which is not active in production.\
  **Purpose:** Tracing changes, error analysis, and defence against abuse.\
  **Storage period:** 90 days, like the other logs.

You choose and run the AI assistant yourself.
What you send to it and what it receives from our server is processed by its provider under its own responsibility and
its own terms.
We do not pass data to the provider of the assistant ourselves.

**Legal basis:** Art. 6(1)(b) GDPR for the use that you request; Art. 6(1)(f) GDPR for the limit of the calls and the
logs (secure and stable operation, tracing changes).

### Linking with Discord

The DCIS has a Discord bot of its own.
It serves to link your Discord account with your user profile, and it delivers the direct messages of the notifications
(see "Notifications").
Your profile page shows a one-time code; you send `/link <code>` to the bot of the DCIS.

When you use the command, Discord transmits a so-called interaction to our server.
It contains your Discord user ID and your username, the ID of the server (guild) if you use the command in a server
channel, the command with the code, and a reply token with which the bot can reply to you; Discord limits its validity
to 15 minutes.
Every interaction is signed by Discord.
The bot checks this signature and rejects requests that do not come from Discord or are older than five minutes.
The username, the server ID, and the reply token are not stored but used only for the reply.

* **Data:** A keyed digest of the code together with the reference to your profile; never the code itself\
  **Purpose:** Checking the code.\
  **Storage period:** The code is valid for ten minutes; it is deleted after its use or after its expiry.

* **Data:** Your Discord ID, stored encrypted in your profile; so that a Discord account is not linked to two profiles,
  also a keyed digest of the Discord ID, from which the ID cannot be calculated back\
  **Purpose:** Delivering the direct messages to you.\
  **Storage period:** Until you remove the link in your profile or your profile is deleted.

* **Data:** Your Discord user ID with a counter of your commands, only in working memory\
  **Purpose:** Limiting the commands per minute, so that nobody can guess codes by trying.\
  **Storage period:** One minute.

The logs of the bot name only the outcome of a command, no Discord user ID and no code.
Discord sends the requests to the bot from its own servers; your IP address does not reach us.

**Legal basis:** Art. 6(1)(b) GDPR; for the limit of the commands, Art. 6(1)(f) GDPR (secure operation).

### Data of the shared campaign

The DCIS runs the shared campaign of the Delphi Council.
Every faction is a tenant of its own: its data is separated from the data of the other factions.
Your roles, on the other hand, apply to all factions.

> **Your operative in the news?** You decide.
> Core Earth News may name an operative only if its handler has allowed it in the DCIS.
> The permission is off at the start, and you can withdraw it at any time.
> The section "Your Consent: Your Operative in Core Earth News" gives the details.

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
* **Portraits**: The DCIS stores an uploaded image together with the internal ID (UUID) of your user profile as its
  owner.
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

### Writing with AI for Decision Points

Orgas can let an AI service evaluate a decision point and help to write its texts.
The AI service is provided by **Anthropic Ireland, Limited** (6th Floor, South Bank House, Barrow Street, Dublin 4,
D04 TR29, Ireland).
Only a button of an orga starts a request; the DCIS never sends data on its own.

![Data flow of evaluating a decision point with AI: an orga presses a button, the DCIS sends the contents to Anthropic Ireland as external service provider, Anthropic and its subprocessors process them also in third countries, and the proposal returns to the orga](image:2658deb5-e1f8-486b-a85a-5e7847228316)

* **What goes to Anthropic:** to evaluate the decision point, all data of the decision point and of the missions,
  briefings, debriefs, reports, and notes to operatives that belong to it.
  This includes the data of the operatives involved, the names in these entries, the outcomes, the free texts, and the
  internal notes of these entries.
* **Your operative too:** if your operative took part in one of these missions, its data can go to Anthropic.
  This applies whether or not you consented to the naming in Core Earth News; that consent concerns Core Earth News
  only.
* **What does not go to Anthropic:** contact data and credentials.
* **Data minimisation:** a request holds the one decision point and the entries that belong to it, not the whole
  campaign.
* **No pseudonymisation:** the DCIS does not replace names with placeholders.
  The names of the operatives and the names in the entries go as they stand.
* **Free text:** descriptions, debriefs, reports, and notes may name persons.
  The DCIS cannot recognise such names.
* **Result:** the answer is a proposal.
  Only an orga takes it over and saves it.
* **Training and rights:** Anthropic may not train its models with the data, and it claims no rights in the results.
* **Logs and metrics:** the DCIS logs no request and no answer.
  It counts the requests, their duration, and the tokens, without content.

**Purpose:** Helping the orgas to write the texts of the shared campaign.\
**Legal basis:** Art. 6(1)(f) GDPR (our interest in evaluating the results of many missions into a world history of the
shared campaign with little effort).
You may object to this processing on grounds relating to your particular situation (Art. 21 GDPR).\
**Recipient and transfer:** Anthropic processes the data as our processor under Art. 28 GDPR.
It also processes them in the USA and other countries, together with Anthropic, PBC (San Francisco, USA) and further
[subprocessors](https://trust.anthropic.com/subprocessors).
Anthropic's list names cloud providers that work worldwide and services in the USA, Canada, and South Africa.
The transfer to these countries is based on the standard contractual clauses of the European Commission
(Art. 46(2)(c) GDPR).
They are part of the [data processing addendum](https://www.anthropic.com/legal/data-processing-addendum) of
Anthropic.\
**Storage period:** the DCIS stores no request and no answer.
Anthropic deletes them within 30 days.
If Anthropic finds that a request breaks its [usage policy](https://www.anthropic.com/legal/aup), it keeps the request
and the answer for up to two years and the results of its safety checks for up to seven years.
It also keeps data longer if the law requires it.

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
You can ask for the deletion of data about you at any time (see "Your Rights").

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
The [Terms of Service](/articles/terms-of-service) govern the rights in your contributions.

**Legal basis:** For keeping the content of the campaign, Art. 6(1)(f) GDPR.
Our legitimate interest and that of the other participants lies in a complete and consistent shared campaign.
For keeping data because of a lawsuit, Art. 17(3)(e) GDPR.

### Factions and cosms from the Torg Codex

The DCIS takes over the factions and the cosms of the campaign automatically from the Torg Codex.
These messages contain only what a reader of the Torg Codex sees without signing in, and no personal data.

## Your Consent: Your Operative in Core Earth News

> **In short:** Core Earth News may name your operative only if you allow it.
> Without your permission, it publishes no article about it.
> You can withdraw the permission at any time.
> Articles that are released by then remain.

Core Earth News is the news portal of the Torg Platform that reports on the shared campaign.
You give, withdraw, and evidence the consent in the DCIS; this section describes it in full.

![Way of the consent: the handler consents in the DCIS, the DCIS stores the evidence and tells Core Earth News, an editor checks and releases articles, the AI service receives data only from version 2026-12-31 on with placeholders, and the handler can withdraw at any time](image:c4564d1a-7b10-43ee-ba7a-2277a295e6cb)

**Your rights:** your copyright in your texts and images stays with you.
The right of use follows § 6 of the [Terms of Service](/articles/terms-of-service).

**What you allow:** Core Earth News may name your operative in all articles about the campaign, for example in an article
about it, about a mission, about a report, or about a note to operatives.
All readers see the released articles, even without an account.
Core Earth News may publish these articles in full on its website and on Discord, and it may send them in full to the
other systems of Torganized Play.
Torganized Play can change or withdraw articles on Discord only as long as it has access to the channels.
Whether this access exists is outside the influence of Torganized Play.
Core Earth News may also send the debriefs and reports in which your operative takes part, with their texts and the
assessment of your operative, to Anthropic Ireland, Limited, whose AI helps the editors to write and translate articles;
Core Earth News replaces the names of operatives with placeholders before it sends the data.
Anthropic processes them also in the USA and other countries, and an editor checks every such text before it is
published.
The consent covers all articles that are published while it exists.

**What Core Earth News does with it:** While your consent exists, Core Earth News takes the name, the description, the
faction, the experience points, and the portrait address of your operative, and the personal debriefs and outcomes of your
operative, into its copy of the data of the DCIS (see "Data Sent to Other Systems of the Torg Platform").
The editors of a faction choose what appears and write the articles.
The [privacy policy of Core Earth News](https://www.core-earth-news.de/articles/data-protection) describes how Core Earth
News processes these copies, the articles, and the writing and translating with AI, in the sections "Data from the DCIS"
and "Writing and translating with AI".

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
The [terms of service of Core Earth News](https://www.core-earth-news.de/articles/terms-of-service) oblige the editors to
name your operative only with your consent in this case as well.
Write to us if this does not happen.

**Purpose:** Naming your operative in the reports on the shared campaign.\
**Legal basis:** Art. 6(1)(a) GDPR (your consent).\
**Storage period:** The consent is valid until it ends; released articles remain without a fixed time limit.

### Wording of the declaration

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
> assessment of my operative, to Anthropic Ireland, Limited, whose AI helps the editors to write and translate articles.
> Anthropic is an external service provider; it processes the data on our behalf and may not use them to train its
> models.
> Core Earth News replaces the names of operatives with placeholders before it sends the data; names in free text stay.
> Anthropic and its subprocessors process the data also in the USA and other countries, on the basis of the standard
> contractual clauses of the European Commission.
> An editor checks every such text before it is published.
> The evaluation of decision points by AI in the DCIS does not rest on this consent; the Privacy Policy of the DCIS
> describes it.
>
> I warrant that I hold all necessary rights to the texts and images of the operative.
> I also warrant that I may use the data of other persons that it contains for this purpose.
> I am at least 16 years old.
> My copyright remains with me; the right of use follows § 6 of the Terms of Service of the DCIS.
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
Bewertung meines Agenten an Anthropic Ireland, Limited senden, deren KI der Redaktion hilft, Artikel zu schreiben und zu
übersetzen.
Anthropic ist ein externer Dienstleister; das Unternehmen verarbeitet die Daten in unserem Auftrag und darf seine
Modelle nicht mit ihnen trainieren.
Core Earth News ersetzt die Namen von Agenten durch Platzhalter, bevor es die Daten sendet; Namen in Freitexten bleiben
stehen.
Anthropic und seine Unterauftragsverarbeiter verarbeiten die Daten auch in den USA und in anderen Ländern, auf Grundlage
der Standardvertragsklauseln der Europäischen Kommission.
Ein Redakteur prüft jeden solchen Text, bevor er veröffentlicht wird.
Die Auswertung von Wendepunkten mit KI im DCIS beruht nicht auf dieser Einwilligung; die Datenschutzerklärung des
DCIS beschreibt sie.</p>
<p>Ich versichere, dass ich alle nötigen Rechte an den Texten und Bildern des Agenten habe.
Ich versichere auch, dass ich die Daten anderer Personen, die er enthält, dafür verwenden darf.
Ich bin mindestens 16 Jahre alt.
Mein Urheberrecht bleibt bei mir; das Nutzungsrecht richtet sich nach § 6 der Nutzungsbedingungen des DCIS.</p>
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

### Evidence of your consent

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

## Data Sent to Other Systems of the Torg Platform

After every change of a data object, the DCIS sends a message (an event) to the message broker of the Torg Platform,
which runs on the same servers.
Other systems of the Torg Platform can receive these messages and store a copy of them.
The DCIS sends such messages about notes to operatives, operatives, missions, the campaign, decision points, briefings,
debriefs, reports, arbitrations, factions and their experience point accounts, and user profiles.

A message contains the full state of the data object after the change.
About persons, it contains:

* **User profiles:** only the internal ID (UUID) and the name; at the deletion of the profile only the ID.
* **Operatives:** the ID of the user profile of the owner, but never the owner's name; in addition the name or the
  pseudonym, cosm, faction, occupation, portrait address, experience points, clearance, money, public description,
  whether the operative is pseudonymised, and whether you consented to the naming in Core Earth News, with
  the version of the declaration.
  The DCIS does not send internal notes, neither of operatives nor of notes to operatives.
  The DCIS sends this data also without your consent; the receiving system decides by the mark of the consent what it
  takes over.
  After a change of the consent, the DCIS sends the message of the operative again every two hours for 24 hours; an admin
  can start the same for all operatives with a consent.
  After a pseudonymisation, the message contains only the pseudonym, no description, and no portrait.
* **Briefings and reports:** the ID and the name of the commander, date, time zone, and location, and the team with the
  IDs of the operatives, the status of their registration, and the approvals of the registration; reports and debriefs
  also the personal debriefs and outcomes of the operatives.
* **Arbitrations:** name, subject, claim, judgment, the IDs and names of the judge, of the person who started the
  arbitration, and of the parties with their role, and the IDs of the arbitration-blocklist.

A message **never** contains credentials (passwords, API keys, tokens) and **never** contact data (email address,
Discord ID), and it contains neither the issuer and the subject of your account, nor your roles, the closing of your
account, your block list, the former owner of an operative, the history of a change with the acting profile and the
texts of the users, the evidence of a consent, or the reason for its end.

**Who receives the messages:** At present, only Core Earth News receives messages of the DCIS, namely about notes to
operatives, missions, decision points, reports, briefings, debriefs, operatives, and the campaign.
Core Earth News stores only the data that an article may use: of an operative, the name, the description, the faction,
the experience points, the portrait address, and the personal debriefs and outcomes only with your consent; without it,
only the ID, the faction, the times, and the marks that the consent is missing and whether the operative is
pseudonymised.
The [privacy policy of Core Earth News](https://www.core-earth-news.de/articles/data-protection) gives the details in the
section "Data from the DCIS".
Before another system receives messages of the DCIS, we add it to this privacy policy.

**Purpose:** Reports on the shared campaign and consistent data in the services of the Torg Platform.\
**Legal basis:** Art. 6(1)(f) GDPR; our legitimate interest and that of the other participants lies in reporting on the
shared campaign.
The use of the data of your operative in Core Earth News is based on your consent (Art. 6(1)(a) GDPR).
You can object to processing under point (f) (see "Your Rights").\
**Storage period:** The message broker holds a message until the receiving system has processed it.
The privacy policy of the receiving system governs how long it stores its copy.

## Notifications

The DCIS can send you notifications by email or as a direct message in Discord.
The operator switches the delivery on; as long as it is off, the DCIS sends nothing.

* **Occasion:** The DCIS notifies you about the arbitrations that concern you: you learn that an arbitration with you
  as a party was created, that an arbitration was assigned to you as judge, and that an arbitration was concluded.
  If no judge is free for an arbitration, the DCIS notifies the admins.
* **Data:** The message contains the name of the arbitration, your role in it, and a link to the arbitration, but
  neither the claim nor the judgment; you see the details only after signing in.
  To deliver the message, the DCIS reads the email address, the Discord ID, and the preferred notification channel
  from your user profile.
  It uses your preferred channel first and the other channel if the preferred one is not possible.
  Without a preference, it sends the direct message in Discord first and uses the email address if the direct message
  is not possible.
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

* **Hetzner Online GmbH** (Industriestr. 25, 91710 Gunzenhausen, Germany): Operation of the servers on which the DCIS
  runs, as a processor under Art. 28 GDPR.
* **Discord** (Discord Inc., USA, or the company named in Discord's privacy policy for your place of residence):
  Discord transmits the interactions to the bot of the DCIS, delivers its replies, and delivers the direct messages of
  the DCIS (see "Linking with Discord" and "Notifications").
  Discord is itself responsible for this.
  Discord receives articles of Core Earth News that name your operative from Core Earth News, not from the DCIS, and only
  with your consent (see "Your Consent: Your Operative in Core Earth News").
* **Mail relay of the operator of the platform**: Delivery of the email notifications of the DCIS to the address in your
  user profile, as a processor under Art. 28 GDPR.
* **Operators of external image servers**: If a portrait in the DCIS is embedded through an external address, that
  server receives the IP address of the viewer when the portrait is shown.
* **IAM system of pandur.org**: holds your registered account and signs you in to the DCIS.
* **Anthropic Ireland, Limited** (Ireland): evaluates a decision point and helps to write its texts on request of an
  orga, as a processor under Art. 28 GDPR (see "Writing with AI for Decision Points").

Within the Torg Platform, the sign-in service is part of the sign-in that you start yourself.
The other systems of the Torg Platform receive data of the DCIS only as the section "Data Sent to Other Systems of the
Torg Platform" describes.
Within the DCIS, other users see your data only under the rules described above.
Core Earth News sends data of your operative to Anthropic only with your consent; for the decision points in the DCIS,
the section "Writing with AI for Decision Points" applies.
Your data is not passed on to other third parties, used for advertising purposes, or sold.

## Transfers to Third Countries

The servers of the DCIS stand in Germany and Finland, that is in the European Union.
Discord is based in the USA.
The requests of the orgas go to Anthropic Ireland, Limited, which processes them also in the USA and other countries on
the basis of the standard contractual clauses (see "Writing with AI for Decision Points").
For companies certified under the EU-US Data Privacy Framework, there is an adequacy decision of the European
Commission (Art. 45 GDPR).
Where Discord is not certified, the transfer takes place because it is necessary for providing the service you
requested (Art. 49(1)(b) GDPR): without a transfer to Discord, the bot cannot reply.
A direct message of the DCIS is delivered by Discord; the transfer is necessary to notify you about the changes to the
system and the status changes (Art. 49(1)(b) GDPR, where there is no adequacy decision).
Articles of Core Earth News that name your operative go to Discord only with your consent (Art. 6(1)(a) GDPR); the
privacy policy of Core Earth News describes the transfers by Core Earth News.
An email goes through the mail relay of the operator of the platform to your mailbox; the provider of your mailbox may
be in a third country, which we cannot influence.

## Storage Periods at a Glance

* Session: until you sign out or until the session ends, with the sign-in service after 30 minutes without activity.
* Assignment of token identities to profiles in working memory: until the entry is removed or until a restart.
* Counters of the calls of the MCP access and of the commands of the Discord bot: one minute.
* Discord link codes: at most ten minutes.
* Notifications: not stored; a failed delivery is retried in memory only.
* Messages to other systems in the message broker: until the receiving system has processed them.
* Cookie `TORG_CONSENT`: one year.
* Cookie `TORG_LANG`: until you close the browser; one year with your consent.
* Cookie `TORG_TZ`: only with your consent, one year.
* List of the last messages in the browser: until you close the tab or sign out.
* Technical logs: 90 days.
* Requests to the AI service: not stored by the DCIS; at Anthropic at most 30 days, longer only after a breach of its
  usage policy or if the law requires it.
* User profile with its API keys, its Discord ID, and its history: as long as the account exists; deletion three years
  after closing.
* Consent to the naming of an operative in Core Earth News: until the withdrawal, the assignment to another handler, the
  deletion of the operative, or the closing of the account.
* Evidence of such a consent: until three years after the deletion of the user profile, counted to the end of the year; in
  a legal dispute until an admin lifts the hold.
* Objects marked as deleted: pseudonymisation and deletion within 14 days as soon as the campaign no longer needs
  them.
* Content of the shared campaign: without a fixed time limit, as long as the campaign is run in the DCIS; after the
  deletion of your account without a link to you.

## Obligation to Provide Data

Using the DCIS is voluntary.
Without signing in, the DCIS shows only the public data.
Without an account at the sign-in service, you cannot write contributions in the DCIS.
Linking with Discord is voluntary; without it, you receive notifications by email only.
The consent to the naming of your operative in Core Earth News is voluntary; without it, you use the DCIS just as with it.

## No Automated Decision-Making and No Profiling

The DCIS automatically checks which roles you have and whether a participation restriction applies, and accordingly
shows you content, functions, or a notice.
This is not a decision with legal effect within the meaning of Art. 22 GDPR.
No profiling takes place.

## Your Rights

Under the GDPR you have the following rights:

* **Access** to the data processed about you (Art. 15 GDPR),
* **Rectification** of inaccurate data (Art. 16 GDPR); you can change your name in the DCIS yourself,
* **Erasure** (Art. 17 GDPR): you delete the API keys and the Discord link in your user profile yourself; for the
  deletion of your account, see above,
* **Restriction of processing** (Art. 18 GDPR),
* **Data portability** (Art. 20 GDPR),
* **Objection** to processing based on Art. 6(1)(f) GDPR on grounds relating to your particular situation
  (Art. 21 GDPR),
* **Withdrawal** of a consent at any time with effect for the future (Art. 7(3) GDPR); the naming of your operatives in Core
  Earth News is based on your consent.
  You withdraw it yourself at the operative in the DCIS.

For requests, write to us at info@paladins-inn.de.

You also have the right to lodge a complaint with a data protection supervisory authority (Art. 77 GDPR), in
particular in the Member State of your residence, your place of work, or the place of the alleged infringement.
The authority responsible for us is:

Der Hessische Beauftragte für Datenschutz und Informationsfreiheit (Hessian Commissioner for Data Protection and Freedom of Information)\
Gustav-Stresemann-Ring 1, 65189 Wiesbaden\
<https://datenschutz.hessen.de>

## Data Security

All connections to the DCIS and between the DCIS, Discord, and Anthropic are encrypted with TLS.
The bot of the DCIS accepts only requests that Discord has signed.
The DCIS stores contact data only encrypted (AES-256 in GCM mode): email addresses and Discord IDs.
The keys of this encryption are kept apart from the database.
Of API keys and Discord link codes, the DCIS stores only a keyed digest, from which the key or the code cannot be
calculated back.
The DCIS stores no passwords.
The DCIS checks your roles and your ownership on every access.

## Minors

The DCIS is not aimed at children.
Only persons who are permitted to use Discord under the Discord terms may use the Discord bot of the DCIS.
We do not knowingly process data of children under 16 years of age without the consent of the persons with parental
responsibility (Art. 8 GDPR).

## Changes to This Privacy Policy

We adapt this privacy policy when the DCIS or the legal situation changes.
The version published here applies in each case; the date above shows the as-of date.
