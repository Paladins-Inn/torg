# Changelog

## [4.3.0](https://github.com/Paladins-Inn/torg/compare/dcis-data-schema/v4.2.0...dcis-data-schema/v4.3.0) (2027-01-01)


### Features

* **dcis:** enforce participation restrictions and block handlers from briefings ([cc6010e](https://github.com/Paladins-Inn/torg/commit/cc6010ef54279d9372ff309a74b13e7ec144b557))


### Dependencies

* use the new releases of the dependencies ([11688c2](https://github.com/Paladins-Inn/torg/commit/11688c2ea3d6022f7a3b635ba9511fca495898fd))

## [4.2.0](https://github.com/Paladins-Inn/torg/compare/dcis-data-schema/v4.1.0...dcis-data-schema/v4.2.0) (2026-12-29)


### Features

* **dcis-data-schema:** add the campaign, the Core Earth Date, the cosms, and the change log ([593989c](https://github.com/Paladins-Inn/torg/commit/593989cb083cdec9893af49a0f9a95784cff4af7))


### Dependencies

* use the new releases of the dependencies ([47f6402](https://github.com/Paladins-Inn/torg/commit/47f640288504e36f9811a59f89bd125db3728f65))

## [4.1.0](https://github.com/Paladins-Inn/torg/compare/dcis-data-schema/v4.0.0...dcis-data-schema/v4.1.0) (2026-12-28)


### Features

* **data:** mark the legal entries of the history of the DCIS ([9baf8e1](https://github.com/Paladins-Inn/torg/commit/9baf8e1ed2473f7a58b59e7542371c3d530c7efc))
* **data:** store the consent to the naming of an operative in the DCIS ([c0cee8b](https://github.com/Paladins-Inn/torg/commit/c0cee8b903459b8291d5047c1687d9fd9f6033e6))


### Bugfixes

* **data:** let an arbitration of the DCIS lose the user profile that started it ([64c46d7](https://github.com/Paladins-Inn/torg/commit/64c46d7a8c8f98404c4af7d9f64cd93a165df527))
* **data:** make the user profile the owner of the images of the DCIS ([cc2ed3e](https://github.com/Paladins-Inn/torg/commit/cc2ed3e39045d4555f5314cb24fe8323deeedd1d))
* **data:** store since when a user profile owns an operative of the DCIS ([0eb7cce](https://github.com/Paladins-Inn/torg/commit/0eb7ccebf2579fa9ce09589d1d085cc93fef4a44))
* **dcis:** derive no time of an assignment from the texts of the history ([82c8ce5](https://github.com/Paladins-Inn/torg/commit/82c8ce50ef2292715cd7332b72459cf41419080c))

## [4.0.0](https://github.com/Paladins-Inn/torg/compare/dcis-data-schema/v3.0.0...dcis-data-schema/v4.0.0) (2026-12-26)


### ⚠ BREAKING CHANGES

* **dcis:** the DCIS needs the Helm chart 4.0.0 with the profiles sso (client of the login, whose service account needs view-users, manage-users, and query-groups), encryption (torg.encryption with key id "local"), jdbc (postgres.injectEnvironment), and discord-bot. The properties dcis.encryption.*, dcis.api-keys.*, and dcis.keycloak-admin.*, the variables SSO_ADMIN_* and DCIS_ENCRYPTION_CURRENTKEY, and the config trees /etc/dcis/database, /etc/dcis/encryption, and /etc/dcis/sso are no longer read. Clients of /api/user-profile get the shared contract of torg-security at once (lower-case roles, new shape and operations; no deprecated old version). API keys of the first version (plain hash without key id) are refused; owners create new keys.
* **core,codex:** /admin/editors and /api/admin/editors are removed; editorial identities are user profiles and the editorial audit references torg_user_profile; the system information is maintained by admins (ROLE_ADMIN); the editorial context has no session of its own; deployments need the chart option encryption with a key.

### Features

* **core,codex:** shared user profiles, role synchronisation, and API keys in torg-security for the Torg Codex ([98aac27](https://github.com/Paladins-Inn/torg/commit/98aac27845198193485d74d4b9b183ee957d0be6))
* **dcis:** profiles, roles, and API keys of the DCIS from torg-security ([39f053a](https://github.com/Paladins-Inn/torg/commit/39f053ab8969ddf58606ab9d769fdd65d0f36e51))

## [3.0.0](https://github.com/Paladins-Inn/torg/compare/dcis-data-schema/v2.1.0...dcis-data-schema/v3.0.0) (2026-12-24)


### ⚠ BREAKING CHANGES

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
* **dcis:** show the decision points on a timeline and serve them below /history ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** show the system information bar and maintain it in an admin menu ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** show times in the time zone of the user and add date, time, zone, and period inputs ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** sign in to the REST API with API keys with roles, maximum lifetimes, and a rate limit ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))


### Bugfixes

* **dcis:** hand the arbitrations of a judge over when an API key finds the role revoked ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** show a rejected manual history entry of missions, briefings, and debriefs instead of failing ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))

## [2.1.0](https://github.com/Paladins-Inn/torg/compare/dcis-data-schema/v2.0.0...dcis-data-schema/v2.1.0) (2026-12-22)


### Features

* **core:** share file-based articles in torg-content with language variants ([01e8eae](https://github.com/Paladins-Inn/torg/commit/01e8eae135bc3ef805832e8a7e00bf13eef627da))
* **dcis:** add factions with a slug ([a8a57d5](https://github.com/Paladins-Inn/torg/commit/a8a57d55e27c6ed7b17b5a0fb49b687afbfd56ac))
* **dcis:** add lists with create buttons, the shared pager and tiles, role self-service, selectable missions by date, and title images ([f0c59de](https://github.com/Paladins-Inn/torg/commit/f0c59de6893668becac2e1e0efa96b5c473801b8))
* **dcis:** add missions, briefings, reports, user profiles, and cosm factions ([734a2d9](https://github.com/Paladins-Inn/torg/commit/734a2d915cbb0a9df0db9c0d8936a6172151d616))
* **dcis:** add the Commander and Handler tabs and the commander factions to the user profile ([89df9a9](https://github.com/Paladins-Inn/torg/commit/89df9a91d3ea9eef43906dbe548f70aad2fe884d))
* **dcis:** add the history of operatives and take the faction out of the URLs ([6485b3c](https://github.com/Paladins-Inn/torg/commit/6485b3c5b9cf87ef4c9a8bf1b504df764a26a59e))

## [2.0.0](https://github.com/Paladins-Inn/torg/compare/dcis-data-schema/v2.0.0-SNAPSHOT...dcis-data-schema/v2.0.0) (2026-12-17)


### Bugfixes

* **dcis:** the version tag of dcis-data-schema no longer claims that changeset identities never change ([fba18ef](https://github.com/Paladins-Inn/torg/commit/fba18ef36ed12be0beff5c0f893cdc01f5c9f92b))
