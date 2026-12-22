---
title: "Changelog"
id: b3a08d46-d21c-48f4-a733-db747f9051f3
---

## Work in Progress
* The cosm badges use the same colours as in the DCIS: Aysle is red, Core Earth is grey, Orrorsh is black, and
  Tharkold is dark red.
* A mail server that cannot be reached no longer takes the Codex out of service.
* Articles such as the changelog can now exist in several languages. The Codex shows the article in the language of
  your session if a translation exists, and in English otherwise.
* Swagger UI now shows that the API key of DriveThruRPG is optional for the catalog API. You can try every request
  without a key, and use **Authorize** to see the content of your library.
* The Codex uses a database connection only while a page really reads or writes data, so more pages can load at the
  same time.
* The operators now measure whether the Codex answers within the promised response times.
* Support can follow the steps of one visit in the logs, so problems you report are easier to trace.
* The Codex counts how often each article is read, so we can see which articles help you most.
* The filters above each list fold away behind **Filters**, so the list starts higher on the page. The search field
  stays visible, and a number next to **Filters** shows how many filters are active.
* In Discord, `/codex list` can now list the members of one list, for example
  `/codex list area:Spell Lists subarea:Cantrips` shows the spells of the list Cantrips that you may read.
* Long lists now load page by page: a list with more than 250 entries shows 100 entries at a time. You can choose
  how many entries a page shows, and the Codex keeps your choice for all lists while you browse.
* The page of a spell list, miracle list, power list, or perk group now shows its members as a table below the
  description. You can sort, search, and filter the members there like any other list.
* Signing out or leaving a tab open until your sign-in expires no longer causes a server error in the background.
* The automated tests of the Codex use invented data only, so they check the same things on every machine.
* The Codex keeps all its data in a database area of its own, the schema `codex`. Every database change records the
  version of the Codex that brought it, and every update marks the database with the versions it installed.

## Version 1.4.0 (2026-12-15)
* Sign-ins can be kept outside the application, so they survive restarts and work on every server of the Codex.
* The source code moved to [github.com/Paladins-Inn/torg](https://github.com/Paladins-Inn/torg).
* Notifications and the library sync indicator now reach you on every server of the Codex. Unread notifications are
  discarded after one hour.
* Info notifications appear in the Codex gold instead of blue.
* If DriveThruRPG does not deliver part of your library, the Codex tries again and then unlocks what it found. A
  notice asks you to sign in again in a few minutes to load the rest.
* You can cancel a running library sync in the sidebar; an interrupted sync restarts by itself, and signing out or in
  again no longer stops it.

## Version 1.3.1 (2026-12-15)
* Fixed data loss that happened during the data migration from yaml based data to the new database.
* Fixed wrongly classified entries during the data migration from yaml based data to the new database.
* Added new publications (104 Threats, 3 Perks, 13 Items, 9 Vehicles, 2 Races, 1 Power List, 1 Spell List):
  * Free RPG Day Special: 8 Threats, 6 Items
  * Nile Empire Digital Only Set (supplement)
  * Session Zero
  * Pan-Pacifica - Operation Soft Sell: 50 Threats, 3 Perks, 3 Vehicles, 1 Races, 1 Power Lists
  * Delphi Missions: Pan-Pacifica: 24 Threats, 6 Items, 5 Vehicles, 2 Shards
  * Dr. Y and the Jiangshi & Kanawa Operations: 7 Threats, 1 Vehicles
  * GenCon Adventures: 15 Threats, 1 Items

## Version 1.3.0 (2026-12-14)
* Added discord bot. Invite the [Torg Codex Discord App](https://discord.com/oauth2/authorize?client_id=1581763075458203829) to ask questions via "/codex ". Try "/codex helm" for a list.
* Made login faster (by approx. 80%). Especially larger DriveThruRPG libraries suffered from long login times. Now they are not fast but faster.

## Version 1.1.0 (2026-12-13)

* Public Announcement of rewrite of Torg Codex on Discord.
* Added [Torg Alternatives](https://codex.torganized-play.org/publications/infiniverse-alternatives-home-rules) ([DriveThrough](https://www.drivethrurpg.com/product/547967))

## Old Changelog

[HTML:<strong>2023-06-19:</strong>]
• added player content from Pan-Pacifica Sourcebook

[HTML:<strong>2022-02-02:</strong>]
• 🇩🇪 German Drivethru books are now treated as equivalent to the English ones

[HTML:<strong>2021-12-20:</strong>]
• added content from Torg or Treat and Orrorsh Digital Only

[HTML:<strong>2021-08-23:</strong>]
• updated Orrorsh books according to the final release
• updated Orrorsh card decks with the final release cards

[HTML:<strong>2021-05-21:</strong>]
• updated <threat:homunculus>, <perk:ingenious>, and <power:awakened-mind> according to errata changes

[HTML:<strong>2021-03-31:</strong>]
• added Infiniverse decks to the [HTML:<a href="/decks">downloadable</a>] card decks
• added all changes from the errata up to [HTML:2021-03-31]

[HTML:<strong>2021-03-21:</strong>]
• added online ready [HTML:<a href="/decks">downloadable</a>] card decks

[HTML:<strong>2021-02-26:</strong>]
• added content from the previews of the Orrorsh Sourcebook, Delphi Missions and A Trifling Matter

[HTML:<strong>2021-01-26:</strong>]
• fixed missing equipment entry on all threats

[HTML:<strong>2021-01-21:</strong>]
• added Cyberpapacy Backer Archetype perks and races from the [HTML:<a href="https://www.drivethrurpg.com/product/311751">Cyberpapacy Digital Only Set</a>]

[HTML:<strong>2021-01-04:</strong>]
• added Infiniverse book [HTML:<a href="https://www.drivethrurpg.com/product/329926">Strike a Chord</a>]
• added Infiniverse book [HTML:<a href="https://www.drivethrurpg.com/product/228364">The Boneyard</a>]
• added Infiniverse book [HTML:<a href="https://www.drivethrurpg.com/product/259366">The Cape May Tribe</a>]
• added Infiniverse books The Storm Knights' Guides to [HTML:<a href="https://www.drivethrurpg.com/product/318004">Realm Runners</a>], [HTML:<a href="https://www.drivethrurpg.com/product/260070">Monster Hunters</a>], [HTML:<a href="https://www.drivethrurpg.com/product/327746">Holomancy</a>], and [HTML:<a href="https://www.drivethrurpg.com/product/297528">Dragon Warriors</a>]

[HTML:<strong>2020-12-31:</strong>]
• fixed Race table on Chrome
• fixed table cosm rotation on Chrome

[HTML:<strong>2020-12-30:</strong>]
• fixed Cosm table on Chrome
• added logout button

[HTML:<strong>2020-12-18:</strong>]
• updated <perk:negation> according to errata changes

[HTML:<strong>2020-12-17:</strong>]
• added new threats <threat:darkness-device>, <threat:drakacanus>, <threat:ebenuscrux>, <threat:rec-pakken>, <threat:apophis>, and <threat:malgest>
• cosm references are now links in threats

[HTML:<strong>2020-12-14:</strong>]
• updated changes in print release of the Tharkold books
• many minor text changes
• added new threats <threat:soldier-blood-on-the-blasted-lands>, <threat:ebinal>, <threat:arla-the-fury>, <threat:tharkold-russian-sso-special-forces-operative>, <threat:kurrior-demon>
• changed stats on <threat:cultech-heavy-hitter> and <threat:thrall-specialist>
• added <spell:mage-dark> to <spell-list:demon-magic> and <spell-list:freedom-magic> lists
• added <power:cloud-mind> to <power-list:the-way> and <power-list:institute> lists
• added missing descriptions to the occultech implants

[HTML:<strong>2020-12-13:</strong>]
• added swim and fly speeds to the move entry of every threat

[HTML:<strong>2020-12-09:</strong>]
• added all changes from the [HTML:2020-12-01] errata
• added this changelog