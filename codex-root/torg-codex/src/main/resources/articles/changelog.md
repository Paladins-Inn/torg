---
title: "Changelog"
id: b3a08d46-d21c-48f4-a733-db747f9051f3
---

All notable changes of the Torg Codex. release-please writes the entries of each release from the Conventional
Commits (ADR-048). The entries up to the first automated release were written by hand.

## [4.1.0](https://github.com/Paladins-Inn/torg/compare/codex/v4.0.0...codex/v4.1.0) (2027-01-01)


### Features

* **codex:** offer the catalogue and the editorial and admin functions to AI assistants over MCP ([f32d1fd](https://github.com/Paladins-Inn/torg/commit/f32d1fd5d492e102ae770d4f56bd98c169341179))
* **codex:** thank Virenerus in the credits ([32051c5](https://github.com/Paladins-Inn/torg/commit/32051c59e36ab89318d9560f722705f4f3b9a665))
* **core:** publish a sitemap and robots rules in the Torg Codex, the DCIS, and Core Earth News ([3364636](https://github.com/Paladins-Inn/torg/commit/336463643190203cbe671186176a19eb438f7f06))
* send events for the data changes of the Torg Codex, the DCIS, and Core Earth News ([22d0e42](https://github.com/Paladins-Inn/torg/commit/22d0e4213070e46e170d9698f17d8576d485d045))
* ship the privacy policy and the terms of service of each system with its application ([8ec6896](https://github.com/Paladins-Inn/torg/commit/8ec68967301329dff39bb2affe7a8adc510c3e35))


### Bugfixes

* **codex:** end Discord sessions of locked or closed user profiles ([a1f5e95](https://github.com/Paladins-Inn/torg/commit/a1f5e9516d689803218ffb23fb9a91d9e8f946e6))
* **codex:** show the icon in the credits with 100x100 px ([9495e82](https://github.com/Paladins-Inn/torg/commit/9495e8260ddd9a0f1b5a6a504c672966d86660a9))


### Dependencies

* bump com.googlecode.owasp-java-html-sanitizer:owasp-java-html-sanitizer ([031bcfc](https://github.com/Paladins-Inn/torg/commit/031bcfcb23954e3e83a167ac963a767e6982bf33))
* use the new releases of the dependencies ([98f48d1](https://github.com/Paladins-Inn/torg/commit/98f48d1c038838fd4574583644689cb58486ee6d))
* use the new releases of the dependencies ([7477335](https://github.com/Paladins-Inn/torg/commit/74773351bfda86f4f2fb813c84b664c0a53b9243))
* use the new releases of the dependencies ([11688c2](https://github.com/Paladins-Inn/torg/commit/11688c2ea3d6022f7a3b635ba9511fca495898fd))

## [4.0.0](https://github.com/Paladins-Inn/torg/compare/codex/v3.2.0...codex/v4.0.0) (2026-12-29)


### ⚠ BREAKING CHANGES

* **codex:** the admin API of the catalogue sends no ETag, takes no If-Match, and answers 409 instead of 412 and 428.

### Features

* **codex-data-open,dcis-data-open:** keep the article about each system in the open data ([5eec9b4](https://github.com/Paladins-Inn/torg/commit/5eec9b45656cdedae84eb299a49bb77fb5f8fd74))
* **codex,dcis,cen:** show the consent dialog and link the cookie settings ([b05a24f](https://github.com/Paladins-Inn/torg/commit/b05a24faabdbb620c89825d9bca979b3784ab480))
* **codex:** keep the revision of a catalogue entry inside the application ([0b305df](https://github.com/Paladins-Inn/torg/commit/0b305df650377a9991f76805f615b46df1aeccaf))
* **codex:** lead the factions as catalogue entries and announce factions and cosms as events ([a4d8771](https://github.com/Paladins-Inn/torg/commit/a4d8771dab5b26ddc52447b1fff96774def66666))
* **codex:** show editors the history of a catalogue entry with the values before and after ([a4d8771](https://github.com/Paladins-Inn/torg/commit/a4d8771dab5b26ddc52447b1fff96774def66666))
* **codex:** show the logo of the Torg Codex in the reader and in the admin interface ([6f20915](https://github.com/Paladins-Inn/torg/commit/6f20915dcae735abdf304dab12d69cc4971fa4e2))
* select page sizes, delete news articles, and show an icon on every action ([605df1b](https://github.com/Paladins-Inn/torg/commit/605df1b936c04dee59e7a05cf1b4d66b3dcba1c8))


### Dependencies

* bump com.googlecode.owasp-java-html-sanitizer:owasp-java-html-sanitizer ([b1b401a](https://github.com/Paladins-Inn/torg/commit/b1b401abfc6ac00a0524b1013b104a60975a1272))
* merge the Dependabot pull request [#126](https://github.com/Paladins-Inn/torg/issues/126) ([7e456e4](https://github.com/Paladins-Inn/torg/commit/7e456e441befd156c233140ee31f0cb18bd063d3))
* use the new releases of the dependencies ([028a399](https://github.com/Paladins-Inn/torg/commit/028a399b61bacb55094a9d2903a33884e0ed66ae))
* use the new releases of the dependencies ([1731cb8](https://github.com/Paladins-Inn/torg/commit/1731cb8f03e42ede75030e2f6c79973327bdf32e))
* use the new releases of the dependencies ([e7a0362](https://github.com/Paladins-Inn/torg/commit/e7a03622c7e57e265a8e51c95551e9c9bea4fbe0))
* use the new releases of the dependencies ([47f6402](https://github.com/Paladins-Inn/torg/commit/47f640288504e36f9811a59f89bd125db3728f65))

## [3.2.0](https://github.com/Paladins-Inn/torg/compare/codex/v3.1.0...codex/v3.2.0) (2026-12-28)


### Features

* **codex:** make the status page of the footer configurable ([a3f2017](https://github.com/Paladins-Inn/torg/commit/a3f2017b00513db970a1ad8f13ccbf684d8cf5c6))
* **dcis:** purge closed user profiles and complete the events and notifications ([7e42f6a](https://github.com/Paladins-Inn/torg/commit/7e42f6a4708b8d7f67f64342969591e44606ecff))
* **events:** exchange CloudEvents between the systems and notify users by their preferred channel ([db8cfd8](https://github.com/Paladins-Inn/torg/commit/db8cfd847d1e2c84f241b170c786acc199a433ae))
* keep deleted operatives with their handler and end revoked roles in running sessions ([0674ade](https://github.com/Paladins-Inn/torg/commit/0674adeaa1b13235c2747f605857528c13e247f2))
* purge closed user profiles with one shared scheduled job ([2e1f7ee](https://github.com/Paladins-Inn/torg/commit/2e1f7eee418e4c5f11f7f620e4c3c3b0a02a931a))
* share the messages to users and the profile button, and own images by the user profile ([d28d738](https://github.com/Paladins-Inn/torg/commit/d28d738151f4bca15fad7a277dc932ce685da0c2))
* show uploaded images with their framing and confirm every action with a toast ([4d62624](https://github.com/Paladins-Inn/torg/commit/4d62624e16c9e7a7b42c84057ece0c3b8996553c))
* write every history entry from its event and never let it prevent an action ([3a2ff87](https://github.com/Paladins-Inn/torg/commit/3a2ff873029be44dba4a3947d8ed94f75b34add6))


### Bugfixes

* **a11y:** fix the high accessibility findings of the Torg Codex and the DCIS ([3c4dc41](https://github.com/Paladins-Inn/torg/commit/3c4dc41d6faba52e65aec6841a24b330cf6fe85a))
* **a11y:** fix the medium accessibility findings of the DCIS and the Torg Codex ([4a1b314](https://github.com/Paladins-Inn/torg/commit/4a1b31471d1cbccbf4d21a78b151f4461ecc2fa1))
* **a11y:** name the errors of the remaining forms at their fields ([c9568c3](https://github.com/Paladins-Inn/torg/commit/c9568c3e28fb545a961854518a7bfc32dda9ab0f))
* **codex:** release the images of a purged user profile ([c3f332d](https://github.com/Paladins-Inn/torg/commit/c3f332dd7fa147e432b03b2e70a9af4e491ff9ed))
* drop the unused event publication registry of Spring Modulith ([c0405d0](https://github.com/Paladins-Inn/torg/commit/c0405d05aa2538a10780af452dd9368173ba33ff))
* remove regular expressions with quadratic or recursive matching ([a5159b0](https://github.com/Paladins-Inn/torg/commit/a5159b0dacc190262593cc5f4eb7acae0d2cecd4))
* **security:** return to the page of origin after an OIDC login ([3ece510](https://github.com/Paladins-Inn/torg/commit/3ece510f5dc1a049b3bbca7a0d6631fcb7b8c68c))
* share the inbound Discord adapter and refuse forged timestamps ([140300b](https://github.com/Paladins-Inn/torg/commit/140300b3f4bca39c02a8b010c85a256efb502dfc))


### Dependencies

* use the new releases of the dependencies ([2ea0d41](https://github.com/Paladins-Inn/torg/commit/2ea0d41312d81ad90ce1c55fc30285504b06d070))
* use the new releases of the dependencies ([40f8938](https://github.com/Paladins-Inn/torg/commit/40f8938cc3f5aeb30c2578edb4b72f262c0e7663))
* use the new releases of the dependencies ([7b19a8d](https://github.com/Paladins-Inn/torg/commit/7b19a8d768bfe83499bf403990a5f5e88513786e))

## [3.1.0](https://github.com/Paladins-Inn/torg/compare/codex/v3.0.0...codex/v3.1.0) (2026-12-26)


### Features

* **codex:** check the state of the user profile on each request ([00790ba](https://github.com/Paladins-Inn/torg/commit/00790baa6ae75ed130acfe039e962c1a6e48fbf4))

## [3.0.0](https://github.com/Paladins-Inn/torg/compare/codex/v2.0.1...codex/v3.0.0) (2026-12-26)


### ⚠ BREAKING CHANGES

* **core,codex:** /admin/editors and /api/admin/editors are removed; editorial identities are user profiles and the editorial audit references torg_user_profile; the system information is maintained by admins (ROLE_ADMIN); the editorial context has no session of its own; deployments need the chart option encryption with a key.
* **codex,dcis:** deployments need the sso option of the microservice chart 4.0.0, Keycloak groups with full group paths in ID and access tokens, and an audience mapper of the client to itself (access token only). EDITORIAL_* variables, the config trees /etc/torg-codex/* and /etc/dcis/sso, the profile discord (now discord-bot), the API audience client, and UMA permissions are gone; groups outside the closed lists grant no role.

### Features

* **codex,dcis:** editorial access with Keycloak groups and the SSO configuration of the Helm chart ([eeccb58](https://github.com/Paladins-Inn/torg/commit/eeccb58f7e21bc4318419913636398527733e49f))
* **codex,dcis:** end the Keycloak session on logout ([91d253f](https://github.com/Paladins-Inn/torg/commit/91d253f468929ebf34f20ad795d0e05a9edc8e4d))
* **codex:** handle the DriveThruRPG key of the profile like the key sign-in ([288bf1e](https://github.com/Paladins-Inn/torg/commit/288bf1e3727dc7c82143dea82ff04257d7fe71da))
* **core,codex:** shared user profiles, role synchronisation, and API keys in torg-security for the Torg Codex ([98aac27](https://github.com/Paladins-Inn/torg/commit/98aac27845198193485d74d4b9b183ee957d0be6))


### Bugfixes

* **codex:** read the audience of the admin API as a YAML list ([b117386](https://github.com/Paladins-Inn/torg/commit/b1173868b06b7e077d35e7c63e02c200d9a6178b))

## [2.0.1](https://github.com/Paladins-Inn/torg/compare/codex/v2.0.0...codex/v2.0.1) (2026-12-24)


### Bugfixes

* **codex:** read the gated assets from the configurable location torg.codex.gated.location ([#79](https://github.com/Paladins-Inn/torg/issues/79)) ([7699550](https://github.com/Paladins-Inn/torg/commit/769955097e5922b66d8a4407b44a96c1406dcda1))

## [2.0.0](https://github.com/Paladins-Inn/torg/compare/codex/v1.6.0...codex/v2.0.0) (2026-12-24)


### ⚠ BREAKING CHANGES

* **dcis:** a JUDGE can no longer delete missions; ORGA and ADMIN delete them as a soft delete.
* **core:** the default time zone torg.i18n.time-zone is UTC instead of Europe/Berlin.
* **dcis:** the user profile REST API (contract 2.0.0) no longer carries the version of a user profile.
* **dcis:** add arbitrations, decision points, API keys, system information, and time zones

### Features

* **codex:** include the time zone script and exclude /torg/js from language and request logs ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **codex:** run the use cases in transactions and provide factories as beans ([2c151cb](https://github.com/Paladins-Inn/torg/commit/2c151cb71782efe6c6d08c5bfb0dda527632ba0e))
* **codex:** show the system information in a bar and let the editor-in-chief maintain it ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **core:** add time zone resolution and date, time, and period functions to torg-i18n ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **core:** fail the start without a delivery channel if torg.notifications.require-channel is set ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **core:** name the author of system information written through the REST API by the user profile ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **core:** route read-only database access to the read-only pool with torg-persistence ([6f1bf88](https://github.com/Paladins-Inn/torg/commit/6f1bf8840d55ef13a8d17a7fcfc314c016af37af))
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
* **dcis:** run the use cases in transactions decided from their driving ports ([efac8ee](https://github.com/Paladins-Inn/torg/commit/efac8ee232cc0c6c30350c59c91ae11574afe6c8))
* **dcis:** show the decision points on a timeline and serve them below /history ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** show the system information bar and maintain it in an admin menu ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** show times in the time zone of the user and add date, time, zone, and period inputs ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** sign in to the REST API with API keys with roles, maximum lifetimes, and a rate limit ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))


### Bugfixes

* address the security and reliability findings of SonarCloud ([0460e35](https://github.com/Paladins-Inn/torg/commit/0460e350505c03db476ec0a2255c7920474bfe9a))
* **codex:** measure the coverage of codex-data and guard the gate in every module ([1207744](https://github.com/Paladins-Inn/torg/commit/1207744e3b0c3c6587a5af59ec7100c618981820))
* **dcis:** hand the arbitrations of a judge over when an API key finds the role revoked ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** show a rejected manual history entry of missions, briefings, and debriefs instead of failing ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))


### Dependencies

* Bump the maven-minor-and-patch group with 3 updates ([#64](https://github.com/Paladins-Inn/torg/issues/64)) ([08596de](https://github.com/Paladins-Inn/torg/commit/08596de95308d81107f38e53109ed9cc88214455))
* update htmx from 2.0.8 to 4.0.2 ([d0755db](https://github.com/Paladins-Inn/torg/commit/d0755dbda4e75c5fe11b83cf57e0bb0cd2d04d57))
* update Spring Boot to 4.2.1 (Tomcat 11.0.30) ([f7b8925](https://github.com/Paladins-Inn/torg/commit/f7b8925d8581d58e0f40342e838ceaf698aed2a6))

## [1.6.0](https://github.com/Paladins-Inn/torg/compare/codex/v1.5.1...codex/v1.6.0) (2026-12-22)


### Features

* **codex:** added link to statuspage to the footer. ([13c1de7](https://github.com/Paladins-Inn/torg/commit/13c1de7224d2bf7e7f2e9bfa1d8fcb65817fcb11))
* **codex:** document the DriveThruRPG API key as optional in Swagger UI ([dca522a](https://github.com/Paladins-Inn/torg/commit/dca522a3390bcfc902d86a0dd44909731c225aba))
* **codex:** switch the language of the articles in the Torg Codex and add a German imprint ([64168c6](https://github.com/Paladins-Inn/torg/commit/64168c69379eba6b8b88182c6e4f8b075127e54b))
* **core:** share file-based articles in torg-content with language variants ([01e8eae](https://github.com/Paladins-Inn/torg/commit/01e8eae135bc3ef805832e8a7e00bf13eef627da))
* **core:** share the legal texts of the Torg Platform and offer articles in several languages ([fc330c1](https://github.com/Paladins-Inn/torg/commit/fc330c190349735b746d142ec1141dff047ec288))
* **core:** show the note of an article in the accent colour of the theme ([a5a7ccd](https://github.com/Paladins-Inn/torg/commit/a5a7ccda93751c20cba6feee43f5500d7344e3b3))
* **dcis:** add missions, briefings, reports, user profiles, and cosm factions ([734a2d9](https://github.com/Paladins-Inn/torg/commit/734a2d915cbb0a9df0db9c0d8936a6172151d616))
* **dcis:** add the observability of the Torg Codex to the DCIS and drop the OTLP tracing key ([e4e22bc](https://github.com/Paladins-Inn/torg/commit/e4e22bcc1e059886b30093eb01d33e692a76190f))
* **dcis:** colour the theme with the cosm of the selected faction ([4a71298](https://github.com/Paladins-Inn/torg/commit/4a712981b6cb832f8d15c57df8768132bb2025cc))
* **dcis:** keep title images safe, send the faction switch to the list, and share the Codex pager ([bca425a](https://github.com/Paladins-Inn/torg/commit/bca425a7555b38501f68c868ded216a8cc43da26))
* **dcis:** link the changelog in the footer of the DCIS and the Torg Codex ([911da02](https://github.com/Paladins-Inn/torg/commit/911da02fde6dd0d89dac928c90cda798aa9bafb4))
* **dcis:** publish the privacy policy and the terms of service as articles of the DCIS and the Torg Codex ([48fa466](https://github.com/Paladins-Inn/torg/commit/48fa466c91f0e88522aa2fbe3a7b34fb5a50062f))
* **dcis:** share the cosm badge colours between the Torg Codex and the DCIS and hide slugs in the faction list ([2ef33ab](https://github.com/Paladins-Inn/torg/commit/2ef33ab32ba641a5e0be66ade7788a4d50445d12))
* **dcis:** show the changelog written by release-please in the Torg Codex and the DCIS ([2867a59](https://github.com/Paladins-Inn/torg/commit/2867a5921c7d0a05d3cba66dca302720ad3ae6ea))


### Bugfixes

* make the full build pass: utility class constructors, line length, and tests that pin old text ([d54b082](https://github.com/Paladins-Inn/torg/commit/d54b0829af0287b9f3b3a02f02ec7ba728bbfbb5))


### Performance

* **codex:** lazy database connections through spring.datasource.connection-fetch ([b870c06](https://github.com/Paladins-Inn/torg/commit/b870c06c2c19be527a214d8cdff3830df1af960d))


### Dependencies

* bump the maven-minor-and-patch group with 15 updates ([#13](https://github.com/Paladins-Inn/torg/issues/13)) ([18eec88](https://github.com/Paladins-Inn/torg/commit/18eec88af8bbc9a88f0d23233057cb006c4162bc))

## [1.5.1](https://github.com/Paladins-Inn/torg/compare/codex/v1.5.0...codex/v1.5.1) (2026-12-17)


### Bugfixes

* **codex:** torg-codex uses the test data of its own version ([89ac803](https://github.com/Paladins-Inn/torg/commit/89ac803014516f1f8247f8b904805ec200f8be13))


### Dependencies

* application images use eclipse-temurin:25-jre-alpine instead of Amazon Corretto ([2bcd41e](https://github.com/Paladins-Inn/torg/commit/2bcd41ebe262e95fa314a345878bd59aeabcd907))

## [1.5.0](https://github.com/Paladins-Inn/torg/compare/codex/v1.5.0-SNAPSHOT...codex/v1.5.0) (2026-12-16)


### ⚠ BREAKING CHANGES

* **codex:** the database updater needs LIQUIBASE_DEFAULT_SCHEMA=codex and an existing schema codex; tables in public are no longer used.
* modules and consumers build on torg-parent and import the BOMs; torg-root is no parent any more.
* the shared parent lives in spring-boot-starter-parent/ and no longer imports torg-root; modules that inherit it import the BOM themselves. Versions and module changelogs are no longer changed by hand.
* **core:** modules that inherit the shared parent reference version 5.0.0-SNAPSHOT instead of 4.2.0.

### Features

* **codex:** all database objects of the Torg Codex live in the schema codex ([a4e9cff](https://github.com/Paladins-Inn/torg/commit/a4e9cff1d0dde763c57917b99c0fd26c153be067))
* **core:** the shared parent has a SemVer version of its own ([547aa3d](https://github.com/Paladins-Inn/torg/commit/547aa3d5e855f7e3b8041d84d601ca5f3ad08a97))


### Bugfixes

* **build:** always run install and deploy for modules restored from the build cache ([6b1adbf](https://github.com/Paladins-Inn/torg/commit/6b1adbf5bd7abdecd5fc76575a13130323ef684f))


### Build

* build parent torg-parent and BOMs for the release components ([4707b2b](https://github.com/Paladins-Inn/torg/commit/4707b2ba189a9e5bbc8b64634e22669892854496))
* release-please manages the versions of the release components ([138d138](https://github.com/Paladins-Inn/torg/commit/138d138c4de89ef3ce52312dff2f2c6f4557670b))

## 1.5.0 (Changes Recorded by Hand Before the Release Automation)

### Breaking Features

* `codex-root` has the parent `torg-parent` instead of `torg-root` (ADR-048). The versions of its modules come from the
  new BOM `codex-bom`, the versions of the core modules from `torg-core-bom` in the version `core.version`. `torg-codex`
  imports both BOMs instead of `torg-root`. Every module runs the JaCoCo coverage gate and Failsafe, as `torg-codex`
  does. `torg-codex` now runs Checkstyle too, and its findings are fixed.

* `codex-data` and `torg-codex` no longer run Liquibase (ADR-047): `liquibase-core` is a `provided` dependency of
  `codex-data`, the main configuration of `codex-data` has no `spring.liquibase` properties, and the application jar
  contains no `liquibase-core`. Only the database updater migrates the database. The tests of `torg-codex` build
  their database with Liquibase in test scope and the test master changelog
  `db/changelog/codex-test.changelog-master.yaml` of `codex-data-test`.

### Features

* `ClassPathArticleRepository` also reads the Markdown articles of the directory that the optional property
  `torg.codex.articles.location` (environment variable `TORG_CODEX_ARTICLES_LOCATION`) names, for example
  `file:/data/articles/` of a mounted data image (ADR-045, ADR-047). It merges them in memory with the articles of
  the class path. Duplicate slugs or ids, also across both sources, fail loudly. Without the property, or if the
  directory does not exist, it reads only the articles of the class path.
* Log field `sessionId` from the core module `torg-observability` (ADR-022): every log line of
  a request carries the correlation id of the session (the `traceId` of its first request) or, without a session, the
  `traceId` of the request. Support finds all log lines of one user session; the HTTP session id is never logged.
* SLO buckets `1500ms`, `2s`, `3s`, and `5s` for `http.server.requests` (previously `2s` and `3s`): the share of
  requests within the response time limits of US02 (1.5 s, 2 s, and 5 s) is now measurable.
* Grafana dashboard for administrators (`docs/modules/ROOT/attachments/grafana-dashboard.json`): CPU, memory, the
  Hikari pool, active sessions by sign-in, HTTP requests by status, catalog retrievals by category, and the response
  time SLAs for web, API, and Discord.
* Reader views of the file-based articles are counted per article as `torg.codex.article.views{slug}` (ADR-045).
  Only existing articles are counted, so the tag values stay bounded by the article files.
* The facets of the reader filter panel collapse into a native `<details>` disclosure (ADR-020). The search field,
  the loading indicator, and **Reset** stay visible; the summary **Filters** shows the number of active facet and tag
  values, and htmx result updates refresh it with an out-of-band swap. The panel is open when a value is active.
  Clearance and cosm stand side by side from the `md` breakpoint.
* `CatalogBrowseQuery.browseMembers` returns the members of a spell list, miracle list, power list, or perk group as
  a table of the member area (`CatalogArea.memberArea()`). The table contains only granted members of a readable
  list (ADR-019), and its facet options come only from these members. The method records no usage.
* Discord: `/codex list` has the optional option `subarea` with autocomplete (ADR-038). For spell lists, miracle
  lists, power lists, and perk groups, it lists the readable members of one list through
  `CatalogBrowseQuery.browseMembers`; the title names the list and links to its detail page. The lookup of the list
  counts one view of the list. Other areas, and `cosm` for spells, miracles, or powers, get a private hint.
* Catalog tables and the publication tiles with more than `250` matching entries are paginated in the web adapter
  (ADR-021): URL parameters `page` and `size` (`50`, `100`, `250`, `500`, `1000`, `all`; default `100`), a bar with
  page links and an **Entries per page** selector, and htmx page updates with `hx-push-url`. A valid `size` is stored
  as session attribute `torg.codex.catalog.pageSize` and applies to all tables of the session (ADR-027); reading
  without a size choice creates no session.
* The detail pages of spell lists, miracle lists, power lists, and perk groups show their members in the category
  table of the member area below the description (ADR-021, ADR-040), with the shared filter panel and results
  fragments. Sorting, search, filters, and pages stay on the detail URL; htmx table updates get the results fragment
  with `Vary: HX-Request`. The list is a fixed, hidden filter, the members start sorted by name, and every request
  counts one view of the list. The former link list of the members is removed.

### Bugfixes

* With the Redis session store (profile `redis`), the end of a notification stream (`GET /notifications/stream`,
  `GET /admin/notifications/stream`) no longer fails with HTTP 500. The stream ends after sign-out or together with
  the session, and then the container dispatches the request again (`ASYNC`). Spring Session saved the deleted
  session again and failed with `IllegalStateException: Session was invalidated`. The request was recorded as
  `uri="/error"`, `status="500"` with a duration of up to 30 minutes, which broke the web SLA of the Grafana
  dashboard. `application-redis.yaml` now sets `spring.session.servlet.filter-dispatcher-types` to `request, error`
  (ADR-024, ADR-027).
* Tests use only synthetic data (ADR-047). Before, the tests of `torg-codex` and `codex-data` read the loaded
  production data, so a test could pass in CI and fail on a machine with the protected data. The censoring tests of
  cosms, decks, and per-publication entries (`CensoringDifferentialTest`, `AlternativeHomeRulesDrmTest`,
  `DeckCensoringDifferentialTest`, `DeckArchiveDownloadTest`, and `PublicationDeckSectionTest`) now run in every
  build against the synthetic base data instead of skipping without the protected data.
* `SyncActionsBrowserTest` no longer fails at random: the cancel test waits until `notifications.js` is loaded before
  it clicks **Cancel sync**. Before, the click could come while the page was still loading its scripts and had no
  click handler.
* `DriveThruRPGServiceParallelLoadTest.ignoresFailuresOfSpeculativePagesBehindTheEnd` no longer fails at random: it
  waits until its executor has finished the speculative page requests before it checks the request for page 3.
  Before, the check could run while that request was still on its way, which happened in 42 of 300 runs.
* The GitHub workflows `torg-codex-container.yml` and `torg-codex-db-update.yml` have failed since 2026-12-15 before
  their build. The following faults are fixed:
  * The version step evaluated `codex-root/torg-codex/pom.xml` outside the Maven reactor, where Maven cannot resolve
    the imported bill of materials (BOM) `torg-root`. The step now evaluates the version inside the reactor (both
    workflows).
  * On a runner with an empty local repository, Maven failed with a `ClassCastException`, because
    `spring-cloud-contract-maven-plugin` was a build extension. The shared parent now binds its goals without the
    extension (see `core-root/CHANGELOG.md`; both workflows).
  * `torg-codex-container.yml` built the image with the repository root as build context, but the `Dockerfile`
    copies `target/app.jar` relative to the module. The build context is now `codex-root/torg-codex`.
* A local `./mvnw clean install` now installs the Torg Codex modules also when the build cache restores them. Before,
  `~/.m2/repository` could keep an older `codex-data` with changelogs that no longer exist, and the private
  repository `torg-data-closed` built against it (see `core-root/CHANGELOG.md`).

### Chores

* The original data of the first Torg Codex (`.orig-data/`) and its import scripts moved from `codex-data` into the
  private repository `torg-data-closed` (ADR-032, ADR-047).
* The workflows `torg-codex-container.yml` and `torg-codex-db-update.yml` also start for changes of the root
  `pom.xml`, of `.mvn/`, of `mvnw`, and of themselves, and they build without the build cache (ADR-036). The database
  updater workflow also starts for changes of the POMs on the path from its modules to the root.
* New module `codex-data-test` with the synthetic test data of the Torg Codex (ADR-047), used only in scope `test`.
  It holds the test master changelog `db/changelog/codex-test.changelog-master.yaml` (the schema master followed by
  the synthetic data), base data with invented names (`SYN-` prefix) for every catalog area, all ownership variants
  (free, `sourcebook-aysle` with a third product, the third product only, and without product), lists with free and
  gated members, decks with synthetic card images below `gated/`, tags, a synthetic `credits.md`, and the shared seed
  `sql/catalog-drm-seed.sql` with its cleanup, which moved from `torg-codex`. Its checks pin the number of rows of
  every area, the censoring cases, and the order of the schema changesets in the test master.
* The tests of `codex-data` use the schema master: `LiquibaseImportIT` is a smoke test of the schema, the changelog
  guard checks the baseline, `ArticleMigrationIT` checks that a fresh schema has no `torg_article`, and the tests of
  the removed migrations and custom changes are removed with them.
* `CatalogPaginationCensoringTest` shows with generated items that censoring decides whether a table pages: the
  anonymous reader sees `245` items without pagination, an owner of `sourcebook-aysle` `265` items on six pages of
  `50`.

* New module `codex-data-open` for the open data of the Torg Codex (ADR-047). It holds the open master changelog
  `codex-open.changelog-master.yaml`, the open loads `2026-12-17-003-migrate` (publications, tags, fully open entries,
  teaser rows with only their teaser fields, child and link rows of the fully open entries, and the free-tier text of
  censored values), and the article `credits.md`, which moved from `torg-codex`. Decks are closed data and are not
  part of it. Its version range of compatible schema versions is the Maven property `torg.data.schema-versions`.
* The checks of `codex-data-open` run against a database that the open master builds and call the use cases of
  `codex-application` for an anonymous caller, without HTTP: the order guard of the open master, the changelog guard
  (SHA-256 manifest and append-only identity list), the scope check (row counts, fully open and teaser rows,
  teaser columns, child and link rows under fully open entries only), the free-tier reading check (every fully open
  entry readable in full, every teaser row returned as a teaser only), the import checks that remain from the former
  `LiquibaseImportIT`, and the check of `credits.md`.
* The scripts `stage-schema-image.sh` (`codex-data`) and `stage-open-image.sh` (`codex-data-open`) stage the build
  contexts of the images `codex-data-schema` and `codex-data-open` from the files that Git tracks. The jar in
  `/schema/lib/` has no `db/` directory, because the database updater would otherwise find every changelog twice.
* The workflow `codex-data-images.yml` builds both images, checks them with the database updater against an empty
  PostgreSQL (four changesets on the first run, none on the second run), and pushes their snapshots to
  `quay.io/paladinsinn/codex-data-schema` and `quay.io/paladinsinn/codex-data-open` from `main`.
* `Dockerfile`s (`FROM scratch`) for the schema image `codex-data-schema` (`/schema/db/`, `/schema/lib/`) and the
  data image `codex-data-open` (`/data/db/`, `/data/articles/`, `/data/torg-data.yaml`, label
  `de.paladins-inn.torg.schema-versions`). Maven generates the metadata file `torg-data.yaml` in
  `codex-data-open/target/docker`.
* `codex-root/torg-codex/build-and-push-images.sh` builds a release locally in one run: `./mvnw install -DskipTests`
  for `torg-codex` and its modules, the application image `quay.io/klenkes74/torg-codex-ng:<version>`, and the full
  database updater `quay.io/klenkes74/torg-codex-db-update:<version>` with `build-full-image.sh`. It pushes both
  images only after both builds succeeded, so the registry never holds only one of them.
* The checks of the real data moved to `codex-data-closed` in the private repository `torg-data-closed` (ADR-047):
  `DeckSeedDataIT`, `PersistenceEquivalenceIT` with `PersistenceEquivalenceHarness`, and
  `PersistedDataSnapshotComparisonTest` of `codex-data`; `DeckAssetConsistencyTest`, `AysleSourcebookSupplementTest`,
  `NewPublicationsTest`, `CatalogCorrectionsTest`, and the characterization replay (`CharacterizationReplayTest`,
  `CharacterizationReplayBodyComparisonTest`, `CharacterizationFixtureCaptureTest`, their helpers, and the 112
  fixtures below `src/test/resources/characterization/`) of `torg-codex`. They are removed here together with
  `ProprietaryCatalogData` and the temporary test excludes of `codex-data` and `torg-codex`. The fixtures held
  protected rules text; `torg-data-closed` records them again at the level of the application ports.
* `build-full-image.sh`, which builds the full database updater `quay.io/klenkes74/torg-codex-db-update`, moved to
  `tools/` of `torg-data-closed`. `build-and-push-images.sh` calls it there (environment variable `CLOSED_REPO`,
  default `../torg-data-closed`).
* Request completion logs of `UserRequestLoggingFilter` follow the status (logging concept, ADR-022): successful
  requests at `DEBUG` (their volume is in `http.server.requests`), the domain outcomes `4xx` at `INFO`, and `5xx` and
  escaping exceptions at `WARN`. Production `INFO` logs no longer list every successful request.
* Integration tests run against PostgreSQL 19 (`postgres:19-alpine`) instead of 17, like the production database
  since 2026-12-15. `TestcontainersConfiguration` no longer takes the floating `postgres:latest`, and the CI check of
  the `torg-codex-db-update` image uses the same image.
* `torg-codex` has the JaCoCo coverage gate of the shared parent (ADR-039): 100 % line, branch, and method
  coverage, which the build did not check before.
* New tests cover the code of `torg-codex` that no test reached before. Unreachable branches are removed:
  `FilterFacetDescriptor` requires a dimension for a grouping facet, `CodexAuthController` rejects a referer with a
  backslash or a control character before it parses the referer, and `TorgCodexApplication.main` hands the exit code
  of a job to `launch(args, exit)`. The unused `EntitySummaryDto`, `EntityDetailDto`, two overloads of
  `TorgMappingSupport`, and convenience constructors of `NavContextViewModel`, `TableViewModel`, and
  `AuthPageViewModel` are removed.
* Test and documentation examples use invented text instead of quotes from protected publications (ADR-047): the
  markup example of `TorgMarkupServiceTest` and the examples of conditional blocks and game tokens in the markup
  syntax concept.

## 1.4.0 (2026-12-15)

### Features

* Cluster events between replicas (ADR-003, ADR-023 amendment): the port `ClusterEventPort` delivers events to every
  replica. Without the profile `messaging` they stay in-process; with it they travel as JSON over Spring Cloud Stream
  (RabbitMQ binder) through the exchange `<prefix>.events` and the stream queue `<prefix>.cluster-events`. The
  application provisions nothing on the broker; a starting replica reads only the replay window (default 4 ×
  heartbeat). The prefix comes from `TORG_CODEX_MESSAGING_PREFIX` (default `torg-codex`).
* Replicated library sync registry (`LibrarySyncRegistry`): every replica keeps the state of all running library
  syncs from the cluster events (heartbeat interval `DRIVETHRU_LIBRARY_SYNC_HEARTBEAT`, default 10 s; stale timeout
  3 ×; replica id from `POD_NAME`).
* Session gauges `torg.codex.sessions.active` and `torg.codex.sessions.active.auth{auth=free-tier|api-key|oidc}`;
  with the profile `redis` they count the sessions in the shared session store.
* Notifications across replicas (ADR-024, amendment 2026-12-15): queued toasts, acknowledgements, authenticated-channel
  registrations and sign-outs travel as cluster events; every replica keeps an idempotent copy of the pending toasts
  and pushes new ones to its own SSE streams. Pending toasts expire `torg.codex.notifications.ttl`
  (`TORG_CODEX_NOTIFICATION_TTL`, default `1h`) after their creation; idle channels and authenticated-channel
  registrations expire after the same time instead of relying on `HttpSessionListener#sessionDestroyed`.
* The live library sync indicator follows the status changes of the library sync runs (`LibrarySyncRunChanged`)
  instead of an `HttpSessionAttributeListener`, which Spring Session does not call.
* `INFO` toasts use the gold of the separator line between sidebar and content with dark text (WCAG AA) instead of
  blue.
* Distributed library sync (ADR-023, amendment 2026-12-15): the background worker no longer writes the
  `HttpSession` and runs with an empty `SecurityContext`. It publishes its run as cluster state: at the start, as a
  heartbeat every `drivethru.library.sync.heartbeat-interval` (default 10 s) with every publication found so far and
  the customer id, and at once on every status change (completed, failed, sign-in required, cancelled). The filter
  `LibrarySyncMergeFilter` in the reader security chain merges newer run state into the session in the request
  thread.
* Watchdog and restart: a run without heartbeat for the stale timeout is marked interrupted on every replica; the
  reader's next request (or the browser's single automatic `POST /library/sync/resume`) restarts it with a newer
  epoch and keeps the publications found so far. Sign-out, a new sign-in with the same key (which attaches to the
  running sync) and a change of replica no longer end a run; a manual reload while a sync runs only reports that it
  runs.
* Cancel button for a running or interrupted library sync in the sidebar (`POST /library/sync/cancel`): the session
  loses the publication roles of the run at once, the worker confirms with its next heartbeat; cancelled runs never
  fill the library cache.
* Sync metrics `torg.codex.library.sync.active` (workers on this replica), `torg.codex.library.sync.ended{reason}`
  (`success`, `incomplete`, `failed`, `reauth-required`, `rejected`, `cancelled`, `stale`) and
  `torg.codex.library.sync.restarted`.
* Retried and skipped library pages (ADR-023, amendment 2026-12-15): `@Retryable` on
  `DriveThruRPGClient#getOrderProducts` (Spring Framework, `@EnableResilientMethods`) repeats a page after a timeout,
  a connection error, `5xx` or `429` after `drivethru.library.load.page-retry-delay` (default 20 s,
  `DRIVETHRU_LIBRARY_PAGE_RETRY_DELAY`), at most `drivethru.library.load.page-retries` times (default 2,
  `DRIVETHRU_LIBRARY_PAGE_RETRIES`). A page that still fails counts as empty: the run completes with the publications
  it found, warns the reader that some permissions may be missing and to sign in again in a few minutes, and the
  incomplete snapshot is not cached. A response that cannot be used and three undelivered pages in a row still fail
  the run.
* `application-redis.yaml`: with the profile `redis` the Torg Codex keeps its sessions in the Redis session store
  (`save-mode: on-set-attribute`, `flush-mode: on-save`, `repository-type: default`).

### Bugfixes

* A browser that closes a page with an open notification stream no longer causes `ERROR` logs:
  `CodexExceptionAdvice` handles `AsyncRequestNotUsableException` at `DEBUG` and renders no error page into the
  unusable response.

### Chores

* Version 1.4.0.
* The container starts the JVM with `-Dio.netty.transport.noNative=true`: Netty (Lettuce, Reactor Netty) uses its Java
  transport and loads no native library, so Java 25 no longer warns about restricted `System::loadLibrary` calls.
* Spring Cloud 2026.0.0 with Spring Cloud Stream; the RabbitMQ and binder auto-configurations are excluded by
  default, profile-expression documents in `application.yaml` select the exclusions for `redis`, `messaging` and
  both.

* Redis session store prepared and opt-in (ADR-027): `application.yaml` excludes the Spring Session and Spring Data
  Redis auto-configurations that the shared parent now brings; the profile `redis` lifts the exclusion. Without it
  the Torg Codex keeps its sessions in the servlet container.
* Session classes `ApiKeyAuthenticationToken`, `DrivethruToken` and `DriveThruResource` declare a fixed
  `serialVersionUID`, so serialized sessions stay readable across releases.
* The source repository moved to https://github.com/Paladins-Inn/torg: the `org.opencontainers.image.source` labels
  of the `torg-codex` and `torg-codex-db-update` images and the accessibility concept point there.

## 1.3.1 (2026-12-15)

### Features

#### Catalog: new publications and publication supplements

New catalog entries per publication and type (proprietary data loads, ADR-037).

| Publication | Threats | Perks | Items | Vehicles | Shards | Races | Power lists |
|---|---:|---:|---:|---:|---:|---:|---:|
| Free RPG Day Special | 8 | – | 6 | – | – | – | – |
| Nile Empire Digital Only Set (supplement) | – | – | – | – | – | – | – |
| Session Zero | – | – | – | – | – | – | – |
| Pan-Pacifica - Operation Soft Sell | 50 | 3 | – | 3 | – | 1 | 1 |
| Delphi Missions: Pan-Pacifica | 24 | – | 6 | 5 | 2 | – | – |
| Dr. Y and the Jiangshi & Kanawa Operations | 7 | – | – | 1 | – | – | – |
| GenCon Adventures | 15 | – | 1 | – | – | – | – |
| **Total** | **104** | **3** | **13** | **9** | **2** | **1** | **1** |
