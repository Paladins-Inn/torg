# Changelog

## [4.0.0](https://github.com/Paladins-Inn/torg/compare/dcis-data-open/v3.0.0...dcis-data-open/v4.0.0) (2026-12-26)


### ⚠ BREAKING CHANGES

* **dcis-data-open:** the open data of the DCIS needs dcis-data-schema 4.0.x; it no longer accepts the schema 3.0.x.

### Bugfixes

* **dcis-data-open:** accept the schema 4.0.0 of the DCIS on torg-security ([488c9ad](https://github.com/Paladins-Inn/torg/commit/488c9ade8624e064166f093c60ece34488c08ab9))

## [3.0.0](https://github.com/Paladins-Inn/torg/compare/dcis-data-open/v2.1.0...dcis-data-open/v3.0.0) (2026-12-24)


### ⚠ BREAKING CHANGES

* **data:** codex-data-open applies only to codex-data-schema [2.0.0,2.1.0), and dcis-data-open only to dcis-data-schema [3.0.0,3.1.0).
* **dcis:** a JUDGE can no longer delete missions; ORGA and ADMIN delete them as a soft delete.
* **core:** the default time zone torg.i18n.time-zone is UTC instead of Europe/Berlin.
* **dcis:** the user profile REST API (contract 2.0.0) no longer carries the version of a user profile.
* **dcis:** add arbitrations, decision points, API keys, system information, and time zones

### Features

* **codex:** include the time zone script and exclude /torg/js from language and request logs ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **codex:** show the system information in a bar and let the editor-in-chief maintain it ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **core:** add time zone resolution and date, time, and period functions to torg-i18n ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **core:** fail the start without a delivery channel if torg.notifications.require-channel is set ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **core:** name the author of system information written through the REST API by the user profile ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **core:** share the system information of the admins as a core function of torg-content ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **core:** store the author of the system information and fail the start clearly without a mail host ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** add a public home page with the open briefings and active notes to operatives ([ab1bebc](https://github.com/Paladins-Inn/torg/commit/ab1bebc978b479a9b15cd610c79387407bb96cda))
* **dcis:** add arbitrations with automatic judge assignment, parties, blocklists, a REST API, and a web UI ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** add arbitrations, decision points, API keys, system information, and time zones ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** add decision points of the campaign with ratings, faction XP accounts, and pie charts ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** assign owners to operatives without owner and show the owner to judges ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** give factions a logo, a favicon, and a symbol image and reference images in articles ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** let ORGA and ADMIN delete missions as a soft delete and add the missions REST API ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** let the owner and the commander approve each other's registrations ([d1c240a](https://github.com/Paladins-Inn/torg/commit/d1c240a96275b35ca055942a0e91594312cfcb50))
* **dcis:** note a blacklisted presiding judge in the arbitration history as a private entry ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** notify the users of arbitrations by Discord and email ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** rebuild the sidebar, add one live region, and show a missing object in place ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** refuse deleting missions for every role and align docs and operations ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** remove the version from the user profile REST API ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** ship the home article as open data ([e2ecbba](https://github.com/Paladins-Inn/torg/commit/e2ecbbab1c18d67e26123a5d1a9088b06043a0c4))
* **dcis:** show the decision points on a timeline and serve them below /history ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** show the system information bar and maintain it in an admin menu ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** show times in the time zone of the user and add date, time, zone, and period inputs ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** sign in to the REST API with API keys with roles, maximum lifetimes, and a rate limit ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** welcome visitors on the home page in English, German, French, and Spanish ([5b56e9f](https://github.com/Paladins-Inn/torg/commit/5b56e9f6794e015f0ca6bb65028e7a69f056bdf8))


### Bugfixes

* **data:** declare the coming schema releases as compatible schema versions ([c08038a](https://github.com/Paladins-Inn/torg/commit/c08038a040f5e8a773eac5f9232c4d642fb82a01))
* **dcis:** hand the arbitrations of a judge over when an API key finds the role revoked ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** show a rejected manual history entry of missions, briefings, and debriefs instead of failing ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** spell "personnel" correctly on the English home page ([ecf764e](https://github.com/Paladins-Inn/torg/commit/ecf764e4a4debbe9dfaa25d089930b94a6173656))

## [2.1.0](https://github.com/Paladins-Inn/torg/compare/dcis-data-open/v2.0.0...dcis-data-open/v2.1.0) (2026-12-22)


### Features

* **dcis:** add factions with a slug ([a8a57d5](https://github.com/Paladins-Inn/torg/commit/a8a57d55e27c6ed7b17b5a0fb49b687afbfd56ac))
* **dcis:** add missions, briefings, reports, user profiles, and cosm factions ([734a2d9](https://github.com/Paladins-Inn/torg/commit/734a2d915cbb0a9df0db9c0d8936a6172151d616))
* **dcis:** add the history of operatives and take the faction out of the URLs ([6485b3c](https://github.com/Paladins-Inn/torg/commit/6485b3c5b9cf87ef4c9a8bf1b504df764a26a59e))
* **dcis:** add the system names of the cosm factions and split Aysle into two factions ([9fb9c81](https://github.com/Paladins-Inn/torg/commit/9fb9c81e7e6607b74517f65dc4d7630309ac0097))


### Bugfixes

* make the full build pass: utility class constructors, line length, and tests that pin old text ([d54b082](https://github.com/Paladins-Inn/torg/commit/d54b0829af0287b9f3b3a02f02ec7ba728bbfbb5))


### Dependencies

* bump the maven-minor-and-patch group with 15 updates ([#13](https://github.com/Paladins-Inn/torg/issues/13)) ([18eec88](https://github.com/Paladins-Inn/torg/commit/18eec88af8bbc9a88f0d23233057cb006c4162bc))

## [2.0.0](https://github.com/Paladins-Inn/torg/compare/dcis-data-open/v2.0.0-SNAPSHOT...dcis-data-open/v2.0.0) (2026-12-17)


### Bugfixes

* **dcis:** the metadata of the open data image of DCIS carries the SPDX header ([8d12fec](https://github.com/Paladins-Inn/torg/commit/8d12feca2e20fd97fb502f46847968e31450e3ea))
