---
title: 'Privacy Policy of Core Earth News'
id: e2f4b6a0-6c1d-4f0e-9a51-7d3c2b8a1f10
---

**Note:** This English translation is provided for convenience only. Only the German version, the [Datenschutzerklärung](/articles/data-protection?lang=de), is legally binding.

As of: 1 January 2027

This privacy policy informs you which personal data is processed when you use **Core Earth News (CEN)**, for which
purposes this happens, and which rights you have under the General Data Protection Regulation (GDPR).
Core Earth News is a news portal that reports on the events of the shared campaign.
It is a service of the Torg Platform, which we run as "Torganized Play".

This privacy policy applies to Core Earth News only.
The other services of the Torg Platform have their own privacy policies and terms of service:

* the **Torg Codex**: [Privacy Policy](https://torg-codex.com/articles/data-protection) and
  [Terms of Service](https://torg-codex.com/articles/terms-of-service),
* the **Delphi Council Information System (DCIS)**:
  [Privacy Policy](https://dcis.torganized-play.org/articles/data-protection) and
  [Terms of Service](https://dcis.torganized-play.org/articles/terms-of-service).

The privacy policy of Discord applies to Discord.
The [Terms of Service](/articles/terms-of-service) govern the use of Core Earth News, and the
[imprint](/articles/imprint) names the provider.

## Controller

The controller within the meaning of Art. 4(7) GDPR is:

Kaiserpfalz EDV-Service, Paladins Inn\
Owner Roland T. Lichti\
Darmstädter Str. 12, 64625 Bensheim, Germany\
Email: info@paladins-inn.de

We have not appointed a data protection officer, because there is no legal obligation to do so (Art. 37 GDPR,
§ 38 BDSG).
If you have questions about data protection, please contact the address above.

## Principles

Core Earth News is built to process as little data as possible:

* Reading is possible without signing in.
  Core Earth News shows all released articles without signing in.
* Credentials are stored **only encrypted**, and passwords not at all.
  Of the API keys of a user profile, we store only a keyed check value (digest), never the key itself.
* If you sign in through the sign-in service, Core Earth News creates a user profile for you.
  Your email address is stored in it encrypted.
* Core Earth News may name your operative from the DCIS **only with your consent**.
  It is switched off until you grant it in the DCIS (see "The consent of the handlers").
* We use no cookies or tools for analysis, advertising, or tracking your behaviour.
* API keys, access tokens, and the ID of your session appear *neither in logs nor in metrics*.

## Hosting

Core Earth News runs on servers of Hetzner Online GmbH, Industriestr. 25, 91710 Gunzenhausen, Germany.
Hetzner operates these servers for us as a processor under Art. 28 GDPR.
A data processing agreement with Hetzner dated 22 December 2026 is in place, with the technical and organisational
measures (TOM).
The servers are located in the data centres in Falkenstein (Germany) and in Finland.
The database, the session store, and the logs are located there as well.

The sign-in service through which you sign in to Core Earth News with a user profile is the identity and access
management system (IAM system, Keycloak) of pandur.org.
Your account there is a registered account (see "Sign-in Through the Sign-in Service").

## Access to the Web Pages

### Connection data

When you call a page or an interface of Core Earth News, your device transmits technically necessary data, for example
your IP address, the address called, the date and time, the preferred language, and the identifier of your browser.

**Purpose:** Delivering the requested content and secure operation.\
**Legal basis:** Art. 6(1)(b) GDPR, insofar as you use a service under the Terms of Service, otherwise Art. 6(1)(f)
GDPR (secure and stable operation).\
**Storage period:** Core Earth News does not write your IP address into its logs.
The ingress that forwards the requests to the application logs IP addresses to fix technical faults. We delete these
logs after 90 days.
At present, we keep no permanently stored logs.

### Cookies and browser storage

On your first visit, Core Earth News asks you which optional cookies it may set.
Before your decision, it sets none of them.
You can change or withdraw your choice at any time in the
[cookie settings](/torg/cookies?returnTo=/articles/data-protection); the link is also at the end of every page.
With a user profile, you find them there in the tab **Cookie settings**.

**Necessary cookies and browser storage** are needed for Core Earth News to work.
You cannot switch them off:

* **Data:** Session cookie with a random session ID\
  **Purpose:** So that the server recognises your sign-in from page to page, and to protect forms against forged
  requests.
  When you only read without signing in, Core Earth News creates no session.\
  **Storage period:** Until you sign out or the session ends. A session with a sign-in through the sign-in service ends
  after 30 minutes without activity.
  While the page for editing an article contains unsaved text, it sends a request every ten minutes so that the session
  does not end.

* **Data:** Cookie `TORG_CONSENT` with your decision on the optional cookies, without an identifier of your person or
  your browser\
  **Purpose:** So that Core Earth News respects your decision and does not ask again on every page.
  Each service of the Torg Platform sets its own cookie.
  We store your decision only in your browser, not on our servers.\
  **Storage period:** One year.

* **Data:** Cookie `TORG_LANG` with the language that you selected\
  **Purpose:** Showing Core Earth News in your language.
  The cookie is created only when you select a language on our page yourself.\
  **Storage period:** Until you close the browser; longer with your consent, see below.

* **Data:** List of the latest messages of Core Earth News in the session storage of your browser (`sessionStorage`)
  while you are signed in: at most 20 entries with title, text, time, and a link where applicable, plus a check value
  that assigns the list to your sign-in.\
  **Purpose:** So that you can read messages again through the bell, for example about a saved change.
  The list stays in your browser; we do not receive it.\
  **Storage period:** Until you close the browser tab, open a page of Core Earth News again after signing out, or
  somebody else signs in in the same tab.

**Legal basis of the necessary cookies and storage:** § 25(2) no. 2 TDDDG for storing and reading in the browser,
because it is strictly necessary for the service that you requested; Art. 6(1)(b) GDPR for the further processing.

**Optional cookies** are set only with your consent.
Without them, you can use Core Earth News without restriction; you then see times in UTC unless your user profile holds
another time zone:

* **Data:** Cookie `TORG_LANG` with the language that you selected, beyond the end of the browser session\
  **Purpose:** So that Core Earth News appears in your language on your next visit.
  With your consent, the cookie also remembers the language of a link with a language parameter that you open.\
  **Storage period:** One year, or until you withdraw your consent.

* **Data:** Cookie `TORG_TZ` with the time zone of your browser, for example `Europe/Berlin`\
  **Purpose:** Showing date and time in your time zone, and pre-filling the time zone when Core Earth News creates a
  new user profile for you.
  Each service of the Torg Platform sets its own cookie.\
  **Storage period:** One year, or until you withdraw your consent.

**Legal basis of the optional cookies:** your consent under § 25(1) TDDDG and Art. 6(1)(a) GDPR.
The withdrawal applies to the future (Art. 7(3) GDPR).

### Technical logs and metrics

For secure operation, the servers log technical events, for example the time, the interface called, the response
status, the processing time, and a random trace ID.
All log lines of a session carry the same correlation ID `sessionId`.
It is a random ID that is not derived from the session ID and cannot be used to take over your session.
It does, however, link all requests of a session, and so it is pseudonymous data.
After you sign out, the next session gets a new correlation ID.

On changes of an article, the logs of Core Earth News contain the ID of the user profile, and the ID and the state of the
article.
On sign-ins and changes of a user profile, they contain its ID and role names.
For the data from the DCIS, they name only the kind, ID, and version of the data object, and for the copy of an image
from another website, the address (host) of that website and the size of the image.
They contain no names, usernames, email addresses, and no texts of the articles.
For the calls by AI assistants, see "Access for AI Assistants (MCP)".

In addition, the servers record aggregated operating figures (metrics), for example the number of calls per page.
They contain no personal data.

**Legal basis:** Art. 6(1)(f) GDPR (security, fault analysis, and stability of the service).\
**Storage period of the logs:** 90 days.

## Sign-in Through the Sign-in Service

You sign in to Core Earth News with a user profile through the sign-in service, the IAM system (Keycloak) of
pandur.org. You have a registered account there.
With this one account, you sign in to all services of the Torg Platform.
The sign-in service stores your account: your username, your name, your email address, your credentials, and the groups
that define your roles.

At registration or, after a change of the texts, at your next sign-in, the sign-in service asks you once whether you
accept the terms of service and acknowledge the privacy policies.
This applies to the texts of all services of the Torg Platform; the sign-in service links them.
It stores with your account the version that you confirmed.

At sign-in, the sign-in service transmits to Core Earth News in a signed token:

* the issuer (the address of the sign-in service) and the subject (a permanent identifier of your account),
* your username and your name,
* your email address,
* your groups and roles.

**Purpose:** Secure sign-in and checking your permissions.\
**Legal basis:** Art. 6(1)(b) GDPR.\
**Storage period:** The account at the sign-in service exists until it is deleted; you can ask us for the deletion at
any time.
Core Earth News stores the tokens themselves only in the session.

## Core Earth News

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
* your roles, which come from the groups of your account at the sign-in service: administrator, editor of all factions,
  or editor of one faction, and the time of the last check of the roles,
* the API keys that you create for AI assistants (see below),
* the times of creation, of the last change, of a lock, and of closing, and the history of the profile with the changes
  of the roles and of the username and the creation and revocation of API keys.

On your profile page, you see and change your data, and you can close your account.
Only you and administrators see your profile.
Core Earth News stores no Discord ID and no DriveThruRPG API key, and sends no notifications.

* **API keys of your profile:** You can create API keys with which an AI assistant uses the access for AI assistants
  (MCP) of Core Earth News (see "Access for AI Assistants (MCP)").
  An API key of Core Earth News is valid only for this access at `/mcp`; Core Earth News has no other interface that
  accepts API keys.
  Core Earth News shows a key only once, right after it is created.
  It stores only a prefix that identifies the key and a keyed check value of the key (HMAC-SHA-256), never the key
  itself, plus the description, the roles, the expiry date, the time of the last use, and a limit of requests.
  The key cannot be calculated back from the check value.
  An API key is deleted when you revoke it or your profile is deleted.
* **No passwords:** Core Earth News stores no passwords; the sign-in service checks your credentials.

The following further data is linked to you:

* **Images:** For every image that you upload or have copied from another website, Core Earth News stores the
  internal ID (UUID) of your user profile as the owner.
  Readers do not see it.
* **System information:** A system information message stores the name of the administrator who wrote it last.
  Only administrators see the name.
* **Articles:** An article stores its authors (see "Authors of the articles").

**Purpose:** Your account in Core Earth News, checking your rights as editor and administrator, and the access for your
AI assistants.\
**Legal basis:** Art. 6(1)(b) GDPR.\
**Storage period:** As long as your account exists.
After the closing, your account is locked immediately.
Three years after the closing, a daily process deletes the profile together with its API keys and its history.
The deletion does not take place as long as a legal dispute is ongoing or expected, or you have agreed to the retention
in writing.
Before it deletes the profile, Core Earth News replaces the ID of your profile at the images with `[deleted]`.
The images and the articles remain.
The name in a system information message remains as well.
For your name as an author, see "Authors of the articles".

### Authors of the articles

An article stores its authors: the internal ID (UUID) of your user profile and your name, if you saved a change of it as
an editor.
Core Earth News names the authors with the display name of their user profile, in the order of their first change.
For the articles released before 31 December 2026, the authors come from the change log of the articles.
Readers of a released article see the names of its authors.
The copies of the released articles to the other systems of Torganized Play carry them, but never the ID of your profile
(see "Events to the other systems of Torganized Play").

**Purpose:** Naming the authors of the reports on the shared campaign.\
**Legal basis:** Art. 6(1)(b) GDPR in conjunction with § 6(3) of the [Terms of Service](/articles/terms-of-service);
Art. 6(1)(f) GDPR (our interest and that of the readers in the naming of the authors of the reports).\
**Storage period:** When your profile is deleted, your name as the author remains with the article; only the ID of your
profile is removed from it.
An author name is part of the published work, so Core Earth News keeps it without a fixed time limit (Art. 6(1)(f)
GDPR; Art. 17(3)(a) GDPR).
You can object to this (see "Your Rights").

### The consent of the handlers

> **In short:** Core Earth News may name your operative only if you allow it in the DCIS.
> Without your permission, it publishes no article about it.
> You can withdraw it at any time.
> Articles published by then remain.

You grant, withdraw, and evidence the consent in the DCIS.
How this works, the wording of the declaration, and the evidence are described in the
[privacy policy of the DCIS](https://dcis.torganized-play.org/articles/data-protection), section "Your consent: your
operative in Core Earth News".
The rules are in the [terms of service of the DCIS](https://dcis.torganized-play.org/articles/terms-of-service).
Core Earth News receives from the DCIS only whether the consent exists for an operative.

![Way of the consent: the handler consents in the DCIS, the DCIS stores the evidence and tells Core Earth News, an editor checks and releases articles, the AI service receives data only from version 2026-12-31 on with placeholders, and the handler can withdraw at any time](image:c4564d1a-7b10-43ee-ba7a-2277a295e6cb)

Your copyright in your texts and images stays with you.
The right of use follows § 6 of the
[terms of service of the DCIS](https://dcis.torganized-play.org/articles/terms-of-service).

**What Core Earth News does on the basis of the consent:**

* Core Earth News may name your operative in all articles about the campaign, for example in an article about it, about
  a mission, about a report, or about a note to operatives: with name, description, faction, and experience points, and
  with a link to its page in the DCIS.
* All readers see the released articles, also without an account.
* Core Earth News may publish these articles in full on its website and on Discord.
  Torganized Play can change or withdraw articles on Discord only as long as it has access to the channels.
  Whether this access exists is outside the influence of Torganized Play.
* Core Earth News may send these articles in full to the other systems of Torganized Play (see "Events to the other
  systems of Torganized Play").
* Core Earth News may send the debriefs and reports in which your operative takes part, with their texts and the
  assessment of your operative, to the AI service of Anthropic (see "Writing and translating with AI").
  This applies only with your consent to the version `2026-12-31` or a later version of the declaration.
  A consent to an earlier version remains valid for the naming, also for the copies to the other systems of Torganized
  Play, but does not cover the processing by the AI service of Anthropic.
  A consent to the version `2026-12-28` also does not cover the publication on Discord.
* The consent applies to all articles that are published while it exists.
  Core Earth News checks it when an article is released.

**When the consent ends**, by your withdrawal or by itself (for example because the operative is assigned to another
handler or deleted, or because your account is closed):

* Core Earth News deletes the draft about your operative if nobody has edited it yet.
* Core Earth News deletes the data of your operative in its copy of the data of the DCIS, also its entries in the teams
  of the debriefs and reports (see "Data from the DCIS").
* The editors can no longer release an edited article about it or with a link to it without your consent.
* Data of your operative no longer goes to the AI service.
* **Released articles remain**, also the copies sent to the other systems by then.
  The editors get a notice and can change or withdraw them.
* The withdrawal applies to the future (Art. 7(3) GDPR).
  The processing until the withdrawal remains lawful.

**What Core Earth News does not recognise:** Core Earth News does not recognise a name that an editor writes into a text
without a link.
The [Terms of Service](/articles/terms-of-service) oblige the editors to name your operative only with your consent in
this case as well.
Write to us if this does not happen.

**Purpose:** Naming your operative in the reports on the shared campaign.\
**Legal basis:** Art. 6(1)(a) GDPR (your consent).\
**Storage period:** Released articles remain without a fixed time limit.

### Data from the DCIS

Core Earth News automatically receives messages from the DCIS about new, changed, and deleted notes to operatives,
missions, decision points, reports, briefings, and operatives, and stores a copy of them.
The copy contains only the data that an article may use:

* of all data objects: ID, factions, and times,
* where present: name, description, result of a report, and the address or ID of the image in the DCIS,
* of **operatives with your consent**: name, description, experience points, faction, and the address of the portrait,
* of **operatives without your consent**: only ID, faction, times, and the technical information that the consent is
  missing and whether the operative is pseudonymised.

Core Earth News also receives the debriefs of the briefings. Of a debrief, the copy contains the name of the mission, the
description, and the outcome. Of the confirmed members of the team of a debrief or report, it contains the ID of the
operative, the personal debrief, and the personal outcome, but **only for operatives with your consent**; without it,
nothing about the operative is stored, and the end of the consent deletes these entries.

Core Earth News does not take over who owns an operative, nor any commanders, registrations, locations, and internal
notes.

The copies become drafts of articles.
The editors of a faction choose what appears and write the articles.
Readers see only released articles and, in the ticker, the names of notes to operatives, missions, and decision points
that the DCIS shows publicly.
If you have consented, a released article can name your operative with its name, description, and experience points.
Only editors see drafts and copies.
When editors search for a link, they see the names of the data objects of their factions and of the public data objects
of all factions, but operatives only with a consent.

When you delete your operative in the DCIS, Core Earth News removes the name, the description, the experience points,
and the address of the portrait from its copy.
The copy then holds no name at all, not even the pseudonym.
Core Earth News deletes a draft that nobody has edited yet.
Core Earth News does not change edited, released, and withdrawn articles itself: the editors get the notice that the data
of a person was removed, and they check the text.
If an article still contains data about you, you can ask for the deletion of this data (see "Your Rights").

**Purpose:** Reports on the shared campaign.\
**Legal basis for operatives:** Art. 6(1)(a) GDPR (your consent, see "The consent of the handlers").
That Core Earth News stores the absence of a consent is based on Art. 6(1)(f) GDPR: only in this way can it respect your
decision.\
**Legal basis for all other contributions** (missions, reports, notes to operatives, decision points, and briefings):
Art. 6(1)(b) GDPR in conjunction with the right of use that § 6 of the
[terms of service of the DCIS](https://dcis.torganized-play.org/articles/terms-of-service) grants and § 6(1) of the
[Terms of Service](/articles/terms-of-service) describes for Core Earth News, otherwise Art. 6(1)(f) GDPR.
Our legitimate interest and that of the other participants lies in reporting on the shared campaign.
You can object to processing under point (f) (see "Your Rights").\
**Storage period:** A draft that nobody edits is deleted 30 days after its last change; drafts about decision points
remain without a fixed time limit.
A copy without an article is deleted 90 days after the last message of the DCIS.
The copy of an operative stays, however, while an article links to the operative or its consent exists.
Edited, released, and withdrawn articles remain with their copy without a fixed time limit.
When your consent for an operative ends, the unedited draft about it and its data in the copy are deleted as soon as Core
Earth News processes the message of the DCIS.

### Writing and translating with AI

Editors can let an AI service write an English article from the copy of a DCIS data object, or translate a text of an
article into another language.
The AI service is provided by **Anthropic Ireland, Limited** (6th Floor, South Bank House, Barrow Street, Dublin 4,
D04 TR29, Ireland).
Only a button of an editor starts a request; Core Earth News never sends data on its own.

![Data flow of writing and translating with AI: an editor presses a button, Core Earth News sends fields with placeholders to Anthropic Ireland as external service provider, Anthropic and its subprocessors process them also in third countries, and the proposal returns to the editor](image:3ec63853-ab02-4332-8b99-d7225237f65e)

* **What goes to Anthropic:** to write, the fields of the copy that an article may use: kind, faction, name,
  description, outcome, Core Earth Date, and the date of the game; for a debrief or report also the personal debriefs and
  outcomes of the confirmed members of the team; for an operative its description and experience points. To translate,
  the English text of the fields that are still empty in the wanted language, also an unsaved one.
* **Operatives:** data of an operative goes to Anthropic only with your consent to the version `2026-12-31` or a later
  version of the declaration (see "The consent of the handlers"). An earlier consent covers the naming only.
* **Data minimisation:** a request holds only the fields listed above, and only those of one object.
* **Pseudonymisation:** operatives appear in the request only as placeholders such as `{{op1}}`, never with their names
  or the links to their pages; the answer gets the links back on our server. Our server can still relate a placeholder
  to a person.
* **Free text:** a description or a debrief may name persons in its free text. Core Earth News cannot recognise such
  names. The editor sees beforehand which data goes to Anthropic.
* **What does not go to Anthropic:** user profiles, contact data, credentials, and the names of the editors.
* **Result:** a text written with AI is a proposal in the form of the editor; only the editor saves it. An article
  with text written or translated with AI shows the EU icon for AI-generated content, unless an editor who checked
  the text turned the label off. A new translation turns it on again.
* **Training and rights:** Anthropic may not train its models with the data, and it claims no rights in the results.
  Every editor who saves such a text is named as an author of the article.
* **Logs and metrics:** Core Earth News logs no request and no answer. It counts the requests, their duration, and the
  tokens, without content.

**Purpose:** Helping the editors to write and translate the reports on the shared campaign.\
**Legal basis:** for data of operatives, Art. 6(1)(a) GDPR (your consent); for the other contributions and the texts of
the editors, Art. 6(1)(f) GDPR (our interest in the reports in four languages with little effort).\
**Recipient and transfer:** Anthropic processes the data as our processor under Art. 28 GDPR. It also processes them in
the USA and other countries, together with Anthropic, PBC (San Francisco, USA) and further
[subprocessors](https://trust.anthropic.com/subprocessors). Anthropic's list names cloud providers that work worldwide
and services in the USA, Canada, and South Africa. The transfer to these countries is based on the standard
contractual clauses of the European Commission (Art. 46(2)(c) GDPR). They are part of the
[data processing addendum](https://www.anthropic.com/legal/data-processing-addendum) of Anthropic.\
**Storage period:** Core Earth News stores no request and no answer. Anthropic deletes them within 30 days. If Anthropic
finds that a request breaks its [usage policy](https://www.anthropic.com/legal/aup), it keeps the request and the answer
for up to two years and the results of its safety checks for up to seven years. It also keeps data longer if the law
requires it.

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

### Events to the other systems of Torganized Play

Core Earth News sends messages (events) about its released articles to the other systems of Torganized Play, so that
they can take over the articles.
The events go through the message broker on our servers.
Drafts and articles in edit send nothing, because no reader sees them.

* **Occasion:** an editor releases an article, for the first time or again after a withdrawal; a released article
  changes in a way that a reader sees, for example because an editor changes a language variant or the images, an editor
  becomes a new author, or an author changes the display name of their user profile; an editor withdraws or deletes a
  released article.
* **Data at release and change:** the article as a reader sees it on its page: ID, version, faction, kind and ID of the
  data object in the DCIS, Core Earth Date and time of the happening, time of the release, addresses of the page and of
  the images, the complete language variants with title, teaser, and full text, whether a text was written with AI, and
  the names of the authors.
  If the article names your operative, the event contains its name as the released text shows it; this happens only
  with your consent (see "The consent of the handlers").
  Of the editors, it contains only the names of the authors, never the ID of a profile.
  It contains no notices to the editors, no drafts, and no former texts.
* **Data at withdrawal and deletion:** only the IDs, the version, the faction, and the kind and ID of the data object in
  the DCIS.
  A receiving system then removes the article.

**Purpose:** Showing the reports on the shared campaign in the other systems of Torganized Play.\
**Legal basis:** for data of operatives, Art. 6(1)(a) GDPR (your consent); for the names of the authors, Art. 6(1)(b)
GDPR in conjunction with § 6(3) of the [Terms of Service](/articles/terms-of-service); otherwise Art. 6(1)(f) GDPR (our
interest in showing the reports in all systems of Torganized Play).\
**Storage period:** Core Earth News does not store the events.
How long a receiving system keeps an article is described in its privacy policy.

### Access for AI assistants (MCP)

Core Earth News offers AI assistants (for example Claude) an access through the Model Context Protocol (MCP) at `/mcp`
and `/mcp/sso`.
The tools of this access give exactly what the web pages show for the same role.

* **Callers:** a call without signing in gets the public view, that is, the released articles.
  With an API key of your user profile in the header `X-API-Key`, or with a token of the sign-in service at `/mcp/sso`,
  the call gets the rights of the roles of your profile (editor, administrator).
* **No session:** the access creates no session and sets no cookies.
* **Limit of requests:** Core Earth News limits the calls per minute and replica: calls without signing in by the
  address of the caller (IP address), all others by their user profile.
  The counters are held in working memory only, for one minute.
* **Metrics:** Core Earth News counts the calls and their duration by tool, outcome, and kind of caller (without
  sign-in, API key, sign-in service), without personal data.
* **Logs:** every call of a writing tool is logged with the tool, the kind of caller, the ID of the user profile, and
  the outcome, never with the arguments.
  Core Earth News logs reading calls only at the level "debug", which is not switched on in production.
* **No administration through MCP:** the access offers no functions for API keys, for closing your own account, and
  for purges.
* **The AI assistant:** you choose and use the AI assistant (for example claude.ai) yourself.
  What you send to it and what it receives from our server is processed by its provider under its own responsibility and
  its own terms.
  We do not pass data to the provider of the assistant ourselves.

**Purpose:** Use of Core Earth News by an AI assistant that you employ; protection against overload and traceability of
writing calls.\
**Legal basis:** Art. 6(1)(b) GDPR for the use that you request; Art. 6(1)(f) GDPR for the limit of requests and the
logs (secure and stable operation, defence against misuse).\
**Storage period:** counters of the limit one minute; logs 90 days.

## Recipients

Your data is transmitted to the following recipients insofar as this is necessary for the service:

* **Hetzner Online GmbH** (Industriestr. 25, 91710 Gunzenhausen, Germany): operation of the servers on which Core
  Earth News runs, as a processor under Art. 28 GDPR.
* **Discord** (Discord Inc., USA, or the company named in the Discord privacy policy for your place of residence): if
  Core Earth News publishes an article on Discord, Discord receives the complete article with its images.
  If the article names your operative, it also contains the operative's data: name, description, faction, experience
  points, and the link to its page in the DCIS.
  This happens only with your consent (see "The consent of the handlers").
  Discord is itself responsible for its processing.
* **IAM system of pandur.org**: keeps your registered account and signs you in to Core Earth News.
* **Anthropic Ireland, Limited** (Ireland): writes and translates texts of Core Earth News at the request of an editor,
  as a processor under Art. 28 GDPR (see "Writing and translating with AI").
* **Operators of other websites**: if an editor takes over an image from another website, that website receives the IP
  address of our server (see "Images from other websites").

Within the Torg Platform, the sign-in service is part of the sign-in process that you start yourself.
The other systems of Torganized Play receive the released articles as described in the section "Events to the other
systems of Torganized Play".
Within Core Earth News, other users see your data only under the rules described above.
There is no disclosure to other third parties, no disclosure for advertising, and no sale of your data.

## Transfers to Third Countries

The servers of Core Earth News are located in Germany and Finland, that is, in the European Union.
Discord has its seat in the USA.
For companies certified under the EU-US Data Privacy Framework, an adequacy decision of the European Commission exists
(Art. 45 GDPR).
Articles of Core Earth News that name your operative go to Discord only with your consent (Art. 6(1)(a) GDPR).
The requests of the editors of Core Earth News go to Anthropic Ireland, Limited, which processes them also in the USA and
other countries on the basis of the standard contractual clauses (see "Writing and translating with AI").

## Storage Periods at a Glance

* Session and sign-in: until you sign out or the session ends, after 30 minutes without activity.
* Cookie `TORG_CONSENT`: one year.
* Cookie `TORG_LANG`: until the browser is closed; one year with your consent.
* Cookie `TORG_TZ`: only with your consent, one year.
* List of the latest messages in the browser: until the tab is closed or until you sign out.
* Technical logs, also the logs of the access for AI assistants: 90 days.
* Counters of the limit of requests of the access for AI assistants: one minute.
* User profile in Core Earth News with its API keys and its history: as long as the account exists; deletion three
  years after the closing.
* Drafts that nobody edits: 30 days after the last change; drafts about decision points without a fixed time limit.
* Copies of the data of the DCIS without an article: 90 days after the last message of the DCIS; the copy of an operative
  stays while an article links to it or its consent exists.
* Edited articles, their images, and the system information messages: without a fixed time limit.
* Names of the authors of the articles: without a fixed time limit, also after the deletion of the user profile.
* Requests to the AI service: not stored by Core Earth News; at most 30 days at Anthropic, longer only after a breach of
  its usage policy or if the law requires it.
* Events to the other systems of Torganized Play: not stored by Core Earth News.

## Obligation to Provide Data

The use of Core Earth News is voluntary.
You can read Core Earth News without an account; you need one only for the editorial work and the administration.
The consent to naming your operative in Core Earth News is voluntary; without it, you use the DCIS exactly as with it.

## No Automated Decision-Making and No Profiling

Core Earth News checks automatically which roles you have and whether a consent to naming an operative exists, and shows
you content or a notice accordingly.
This is no decision with legal effect within the meaning of Art. 22 GDPR.
No profiling takes place.

## Your Rights

Under the GDPR, you have the following rights:

* **Access** to the data processed about you (Art. 15 GDPR),
* **Rectification** of incorrect data (Art. 16 GDPR); you can change your name in Core Earth News yourself,
* **Erasure** (Art. 17 GDPR): by signing out, you delete your session; you delete the API keys in your user profile
  yourself by revoking them; for the deletion of your account, see above,
* **Restriction of processing** (Art. 18 GDPR),
* **Data portability** (Art. 20 GDPR),
* **Objection** to processing based on Art. 6(1)(f) GDPR on grounds relating to your particular situation
  (Art. 21 GDPR),
* **Withdrawal** of a consent at any time with effect for the future (Art. 7(3) GDPR); the naming of your operatives in
  Core Earth News is based on your consent.
  You withdraw it yourself at the operative in the DCIS.

For requests, write to us at info@paladins-inn.de.

You also have the right to lodge a complaint with a data protection supervisory authority (Art. 77 GDPR), in particular
in the member state of your habitual residence, your place of work, or the place of the alleged infringement.
The authority responsible for us is:

Der Hessische Beauftragte für Datenschutz und Informationsfreiheit\
Gustav-Stresemann-Ring 1, 65189 Wiesbaden, Germany\
<https://datenschutz.hessen.de>

## Data Security

All connections to Core Earth News and between Core Earth News, Discord, and Anthropic are encrypted with TLS.
Core Earth News stores contact data only encrypted (AES-256 in GCM mode): email addresses.
The keys of this encryption are kept separately from the database.
Of API keys, Core Earth News stores only a keyed check value from which the key cannot be calculated back.
Core Earth News stores no passwords.
Core Earth News checks your roles on every access.

## Minors

Core Earth News is not aimed at children.
We do not knowingly process data of children under 16 without the consent of the holders of parental responsibility
(Art. 8 GDPR).

## Changes to This Privacy Policy

We adapt this privacy policy when Core Earth News or the legal situation changes.
The version published here applies; the date at the top shows the status.
