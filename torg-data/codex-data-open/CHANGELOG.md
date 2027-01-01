# Changelog

## [3.2.0](https://github.com/Paladins-Inn/torg/compare/codex-data-open/v3.1.0...codex-data-open/v3.2.0) (2027-01-01)


### Features

* **codex:** thank Virenerus in the credits ([32051c5](https://github.com/Paladins-Inn/torg/commit/32051c59e36ab89318d9560f722705f4f3b9a665))
* ship the privacy policy and the terms of service of each system with its application ([8ec6896](https://github.com/Paladins-Inn/torg/commit/8ec68967301329dff39bb2affe7a8adc510c3e35))


### Dependencies

* use the new releases of the dependencies ([c05c4cc](https://github.com/Paladins-Inn/torg/commit/c05c4ccc171fbb784ab7d23d5bd659ae18801403))
* use the new releases of the dependencies ([11688c2](https://github.com/Paladins-Inn/torg/commit/11688c2ea3d6022f7a3b635ba9511fca495898fd))

## [3.1.0](https://github.com/Paladins-Inn/torg/compare/codex-data-open/v3.0.1...codex-data-open/v3.1.0) (2026-12-29)


### Features

* **codex-data-open,dcis-data-open,cen-data-open:** describe each system in four languages and link the source code ([95b6377](https://github.com/Paladins-Inn/torg/commit/95b637709c7e798ab4353efb33409aa81f3ac11c))
* **codex-data-open,dcis-data-open:** keep the article about each system in the open data ([5eec9b4](https://github.com/Paladins-Inn/torg/commit/5eec9b45656cdedae84eb299a49bb77fb5f8fd74))
* **codex-data-open:** add the eleven factions ([96b21e0](https://github.com/Paladins-Inn/torg/commit/96b21e0ae009897904b69f32798d9598f934e513))


### Bugfixes

* **codex-data-open:** include the wider audit tables of the catalogue ([da23686](https://github.com/Paladins-Inn/torg/commit/da236869b2a2c84c10cd8eb40943f367cd430792))


### Dependencies

* use the new releases of the dependencies ([859abd3](https://github.com/Paladins-Inn/torg/commit/859abd3eea45159b0990bba28f27f22f55237292))
* use the new releases of the dependencies ([028a399](https://github.com/Paladins-Inn/torg/commit/028a399b61bacb55094a9d2903a33884e0ed66ae))
* use the new releases of the dependencies ([47f6402](https://github.com/Paladins-Inn/torg/commit/47f640288504e36f9811a59f89bd125db3728f65))

## [3.0.1](https://github.com/Paladins-Inn/torg/compare/codex-data-open/v3.0.0...codex-data-open/v3.0.1) (2026-12-28)


### Bugfixes

* **a11y:** fix the high accessibility findings of the Torg Codex and the DCIS ([3c4dc41](https://github.com/Paladins-Inn/torg/commit/3c4dc41d6faba52e65aec6841a24b330cf6fe85a))
* **data:** make the user profile the owner of the images of the Torg Codex ([dae7332](https://github.com/Paladins-Inn/torg/commit/dae7332062b5073862ebe2a7ff3718be2f389011))


### Dependencies

* use the new releases of the dependencies ([35e2141](https://github.com/Paladins-Inn/torg/commit/35e2141bfe1a148dc5c1f933712e901323b6ba80))
* use the new releases of the dependencies ([2ea0d41](https://github.com/Paladins-Inn/torg/commit/2ea0d41312d81ad90ce1c55fc30285504b06d070))

## [3.0.0](https://github.com/Paladins-Inn/torg/compare/codex-data-open/v2.0.0...codex-data-open/v3.0.0) (2026-12-26)


### ⚠ BREAKING CHANGES

* **codex-data-open:** codex-data-open accepts only codex-data-schema [3.0.0,3.1.0).
* **core,codex:** /admin/editors and /api/admin/editors are removed; editorial identities are user profiles and the editorial audit references torg_user_profile; the system information is maintained by admins (ROLE_ADMIN); the editorial context has no session of its own; deployments need the chart option encryption with a key.

### Features

* **core,codex:** shared user profiles, role synchronisation, and API keys in torg-security for the Torg Codex ([98aac27](https://github.com/Paladins-Inn/torg/commit/98aac27845198193485d74d4b9b183ee957d0be6))


### Bugfixes

* **codex-data-open:** accept the schema 3.0.0 of torg-security ([b047836](https://github.com/Paladins-Inn/torg/commit/b0478363623e8e4f7f5e7a3e6a4129a05ba6970f))

## [2.0.0](https://github.com/Paladins-Inn/torg/compare/codex-data-open/v1.5.2...codex-data-open/v2.0.0) (2026-12-24)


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

* **data:** declare the coming schema releases as compatible schema versions ([c08038a](https://github.com/Paladins-Inn/torg/commit/c08038a040f5e8a773eac5f9232c4d642fb82a01))
* **dcis:** hand the arbitrations of a judge over when an API key finds the role revoked ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** show a rejected manual history entry of missions, briefings, and debriefs instead of failing ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))

## [1.5.2](https://github.com/Paladins-Inn/torg/compare/codex-data-open/v1.5.1...codex-data-open/v1.5.2) (2026-12-22)


### Dependencies

* bump the maven-minor-and-patch group with 15 updates ([#13](https://github.com/Paladins-Inn/torg/issues/13)) ([18eec88](https://github.com/Paladins-Inn/torg/commit/18eec88af8bbc9a88f0d23233057cb006c4162bc))

## [1.5.1](https://github.com/Paladins-Inn/torg/compare/codex-data-open/v1.5.0...codex-data-open/v1.5.1) (2026-12-17)


### Bugfixes

* **data:** the open data of the Torg Codex holds no purchase teasers ([fce967d](https://github.com/Paladins-Inn/torg/commit/fce967dbcdb7f7549c8d7485b8dee1abff4bfd18))
