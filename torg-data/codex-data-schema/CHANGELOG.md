# Changelog

## [3.1.1](https://github.com/Paladins-Inn/torg/compare/codex-data-schema/v3.1.0...codex-data-schema/v3.1.1) (2027-01-01)


### Dependencies

* use the new releases of the dependencies ([11688c2](https://github.com/Paladins-Inn/torg/commit/11688c2ea3d6022f7a3b635ba9511fca495898fd))

## [3.1.0](https://github.com/Paladins-Inn/torg/compare/codex-data-schema/v3.0.2...codex-data-schema/v3.1.0) (2026-12-29)


### Features

* **codex-data-schema:** add the factions and the change log of the catalogue ([1a0a9ca](https://github.com/Paladins-Inn/torg/commit/1a0a9cad2950d350bcff93d5b48d17e077b930db))


### Bugfixes

* **codex-data-schema:** let the audit tables take every value of the catalogue ([3269bb0](https://github.com/Paladins-Inn/torg/commit/3269bb0c8a614a225792c5b73ad6d3b84ece6696))


### Dependencies

* use the new releases of the dependencies ([47f6402](https://github.com/Paladins-Inn/torg/commit/47f640288504e36f9811a59f89bd125db3728f65))

## [3.0.2](https://github.com/Paladins-Inn/torg/compare/codex-data-schema/v3.0.1...codex-data-schema/v3.0.2) (2026-12-28)


### Bugfixes

* **data:** make the user profile the owner of the images of the Torg Codex ([dae7332](https://github.com/Paladins-Inn/torg/commit/dae7332062b5073862ebe2a7ff3718be2f389011))
* **data:** ship the new columns of the images and the user profiles with the schema of the Torg Codex ([3d11d45](https://github.com/Paladins-Inn/torg/commit/3d11d45bb67e19ae1609ee48b9d7e77fc2c19b4c))

## [3.0.1](https://github.com/Paladins-Inn/torg/compare/codex-data-schema/v3.0.0...codex-data-schema/v3.0.1) (2026-12-26)


### Bugfixes

* **codex-data-schema:** ship the history visibility of torg-security ([bdd3d6b](https://github.com/Paladins-Inn/torg/commit/bdd3d6ba16cbb2e7a237b8cf5eafe26bcc0967d1))

## [3.0.0](https://github.com/Paladins-Inn/torg/compare/codex-data-schema/v2.0.0...codex-data-schema/v3.0.0) (2026-12-26)


### ⚠ BREAKING CHANGES

* **core,codex:** /admin/editors and /api/admin/editors are removed; editorial identities are user profiles and the editorial audit references torg_user_profile; the system information is maintained by admins (ROLE_ADMIN); the editorial context has no session of its own; deployments need the chart option encryption with a key.

### Features

* **core,codex:** shared user profiles, role synchronisation, and API keys in torg-security for the Torg Codex ([98aac27](https://github.com/Paladins-Inn/torg/commit/98aac27845198193485d74d4b9b183ee957d0be6))

## [2.0.0](https://github.com/Paladins-Inn/torg/compare/codex-data-schema/v1.6.0...codex-data-schema/v2.0.0) (2026-12-24)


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
* **dcis:** add arbitrations with automatic judge assignment, parties, blocklists, a REST API, and a web UI ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** add arbitrations, decision points, API keys, system information, and time zones ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** add decision points of the campaign with ratings, faction XP accounts, and pie charts ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** assign owners to operatives without owner and show the owner to judges ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** give factions a logo, a favicon, and a symbol image and reference images in articles ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** let ORGA and ADMIN delete missions as a soft delete and add the missions REST API ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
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


### Dependencies

* update Spring Boot to 4.2.1 (Tomcat 11.0.30) ([f7b8925](https://github.com/Paladins-Inn/torg/commit/f7b8925d8581d58e0f40342e838ceaf698aed2a6))

## [1.6.0](https://github.com/Paladins-Inn/torg/compare/codex-data-schema/v1.5.1...codex-data-schema/v1.6.0) (2026-12-22)


### Features

* **core:** share file-based articles in torg-content with language variants ([01e8eae](https://github.com/Paladins-Inn/torg/commit/01e8eae135bc3ef805832e8a7e00bf13eef627da))

## [1.5.1](https://github.com/Paladins-Inn/torg/compare/codex-data-schema/v1.5.0...codex-data-schema/v1.5.1) (2026-12-17)


### Bugfixes

* **data:** the version tag of codex-data-schema no longer claims that changeset identities never change ([3122212](https://github.com/Paladins-Inn/torg/commit/31222122a76a6fd0475c436f7b46f9bff42e57fe))
