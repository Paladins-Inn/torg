# Changelog: Torg core (`core-root`)

All notable changes of the shared Torg core modules. release-please writes the entries of each release
from the Conventional Commits (ADR-048). The entries up to the first automated release were written by hand.

## [4.1.0](https://github.com/Paladins-Inn/torg/compare/core/v4.0.0...core/v4.1.0) (2027-01-01)


### Features

* **cen:** delete an article from its editing page ([3055c04](https://github.com/Paladins-Inn/torg/commit/3055c0471ce4f598a537f13619de2d4afe59c683))
* **cen:** show the AI label beside the headline and on the teaser tiles ([3055c04](https://github.com/Paladins-Inn/torg/commit/3055c0471ce4f598a537f13619de2d4afe59c683))
* **cen:** translate articles by language tabs and confirm them by saving ([3055c04](https://github.com/Paladins-Inn/torg/commit/3055c0471ce4f598a537f13619de2d4afe59c683))
* **cen:** write and translate articles with AI, name their authors, and show the debriefs ([f3a71e7](https://github.com/Paladins-Inn/torg/commit/f3a71e705721776530dbd49fbd5383771ce04ebb))
* **core:** add the Skynet off switch torg.skynet.kill for all AI functions ([3055c04](https://github.com/Paladins-Inn/torg/commit/3055c0471ce4f598a537f13619de2d4afe59c683))
* **core:** add time to live and additional headers to torg-events ([bded4dc](https://github.com/Paladins-Inn/torg/commit/bded4dc10cf35565ee9ef5dc07486df38e14ec95))
* **core:** add torg-ai for text generation with Anthropic through Spring AI ([e69db70](https://github.com/Paladins-Inn/torg/commit/e69db7011dc9176b48cbdd60e65f5791ee89c084))
* **core:** add torg-mcp, the shared MCP server of the applications ([4dc1ec6](https://github.com/Paladins-Inn/torg/commit/4dc1ec661b17e23b047a7927760c4e23c8fbcb38))
* **core:** let the article fragment show an addon beside the title ([3055c04](https://github.com/Paladins-Inn/torg/commit/3055c0471ce4f598a537f13619de2d4afe59c683))
* **core:** publish a sitemap and robots rules in the Torg Codex, the DCIS, and Core Earth News ([3364636](https://github.com/Paladins-Inn/torg/commit/336463643190203cbe671186176a19eb438f7f06))
* **dcis:** add the declaration version 2026-12-31 with copies to other systems and AI processing ([b0d98b0](https://github.com/Paladins-Inn/torg/commit/b0d98b016bef82f665be751afd9797b1100dda59))
* **dcis:** enforce participation restrictions and block handlers from briefings ([cc6010e](https://github.com/Paladins-Inn/torg/commit/cc6010ef54279d9372ff309a74b13e7ec144b557))
* ship the privacy policy and the terms of service of each system with its application ([8ec6896](https://github.com/Paladins-Inn/torg/commit/8ec68967301329dff39bb2affe7a8adc510c3e35))


### Bugfixes

* **codex:** end Discord sessions of locked or closed user profiles ([a1f5e95](https://github.com/Paladins-Inn/torg/commit/a1f5e9516d689803218ffb23fb9a91d9e8f946e6))
* **core,dcis:** limit API keys with campaign roles to the privileged lifetime ([c605158](https://github.com/Paladins-Inn/torg/commit/c605158a0840e2a47934be02f55f268dfa9e22ec))


### Dependencies

* bump com.googlecode.owasp-java-html-sanitizer:owasp-java-html-sanitizer ([031bcfc](https://github.com/Paladins-Inn/torg/commit/031bcfcb23954e3e83a167ac963a767e6982bf33))
* use the new releases of the dependencies ([11688c2](https://github.com/Paladins-Inn/torg/commit/11688c2ea3d6022f7a3b635ba9511fca495898fd))

## [4.0.0](https://github.com/Paladins-Inn/torg/compare/core/v3.2.0...core/v4.0.0) (2026-12-29)


### ⚠ BREAKING CHANGES

* **core:** the REST API of the user profiles has no field version any more, in requests and responses.

### Features

* **codex,dcis,cen:** show the consent dialog and link the cookie settings ([b05a24f](https://github.com/Paladins-Inn/torg/commit/b05a24faabdbb620c89825d9bca979b3784ab480))
* **core:** Added XP handling to ClearanceLevel. ([d08bd25](https://github.com/Paladins-Inn/torg/commit/d08bd257ad85dd63ed2eb8593bb972777dcc80dd))
* **core:** ask for consent before optional cookies are set ([33b6437](https://github.com/Paladins-Inn/torg/commit/33b6437e2a84c1aaa38f5dfdc0b069cafa71d186))
* **core:** explain the consent to optional cookies in the data protection article ([7bb7dce](https://github.com/Paladins-Inn/torg/commit/7bb7dcea317006d499b7966208fd8814b1d2b1ab))
* **core:** filter and sort the user profiles by a key of the application ([edecb00](https://github.com/Paladins-Inn/torg/commit/edecb00a4cee3ad1134657539648a391c709de0c))
* **core:** keep the version of a user profile inside the application ([7e074e4](https://github.com/Paladins-Inn/torg/commit/7e074e493d65682d0d6feae402cb8b7ac69b3256))
* **core:** name Discord in the privacy policy and in the terms of service ([edecb00](https://github.com/Paladins-Inn/torg/commit/edecb00a4cee3ad1134657539648a391c709de0c))
* **core:** record changes of data objects and share the display of their history ([edecb00](https://github.com/Paladins-Inn/torg/commit/edecb00a4cee3ad1134657539648a391c709de0c))
* **core:** remember the language of a foreign link only with consent ([4374c9b](https://github.com/Paladins-Inn/torg/commit/4374c9bd888dc1148448f998c00d6c6d09897969))
* **core:** show the applied database changes as a shared page fragment ([edecb00](https://github.com/Paladins-Inn/torg/commit/edecb00a4cee3ad1134657539648a391c709de0c))
* **core:** show the cookie settings in a tab of the own user profile ([96ca9ee](https://github.com/Paladins-Inn/torg/commit/96ca9ee223bead55357931ad9f9b65b70b1136ba))
* select page sizes, delete news articles, and show an icon on every action ([605df1b](https://github.com/Paladins-Inn/torg/commit/605df1b936c04dee59e7a05cf1b4d66b3dcba1c8))


### Bugfixes

* **core:** check long names and texts without a deep stack or backtracking ([edecb00](https://github.com/Paladins-Inn/torg/commit/edecb00a4cee3ad1134657539648a391c709de0c))
* **core:** complete the XP thresholds of ClearanceLevel ([ac2b5f0](https://github.com/Paladins-Inn/torg/commit/ac2b5f0d6758ff65466aaf6b1e85f7958e15e337))
* **core:** report every failure of the HTTP client as a failed image import ([3cc0853](https://github.com/Paladins-Inn/torg/commit/3cc08537470b5fdb05cf3112105aa94c9c7ea5ae))


### Dependencies

* bump com.googlecode.owasp-java-html-sanitizer:owasp-java-html-sanitizer ([b1b401a](https://github.com/Paladins-Inn/torg/commit/b1b401abfc6ac00a0524b1013b104a60975a1272))
* merge the Dependabot pull request [#116](https://github.com/Paladins-Inn/torg/issues/116) ([6cb7a30](https://github.com/Paladins-Inn/torg/commit/6cb7a3035976af40b90e3aec678eee6940a504b4))
* merge the Dependabot pull request [#126](https://github.com/Paladins-Inn/torg/issues/126) ([7e456e4](https://github.com/Paladins-Inn/torg/commit/7e456e441befd156c233140ee31f0cb18bd063d3))
* use the new releases of the dependencies ([47f6402](https://github.com/Paladins-Inn/torg/commit/47f640288504e36f9811a59f89bd125db3728f65))

## [3.2.0](https://github.com/Paladins-Inn/torg/compare/core/v3.1.1...core/v3.2.0) (2026-12-28)


### Features

* **core:** let an application show the result of every change of a request ([1e9aafc](https://github.com/Paladins-Inn/torg/commit/1e9aafc38a5d8b3da77bb4a1687f58e1e888749a))
* **core:** share an accessible image field with safe import and non-destructive framing ([d7fea49](https://github.com/Paladins-Inn/torg/commit/d7fea490b990c90e1fd520ed50fb3c2e6fc40337))
* **core:** share the Markdown editor, frame stored images, and scope role groups ([8d6022b](https://github.com/Paladins-Inn/torg/commit/8d6022bfa97a8230ac2d0b5a9a5ad2c416eda9ec))
* **dcis:** publish user profile events and notify arbitration parties on conclusion and deletion ([4431349](https://github.com/Paladins-Inn/torg/commit/443134991e4dc78b173fb6b8a78cbe445813e29a))
* **dcis:** purge closed user profiles and complete the events and notifications ([7e42f6a](https://github.com/Paladins-Inn/torg/commit/7e42f6a4708b8d7f67f64342969591e44606ecff))
* **events:** exchange CloudEvents between the systems and notify users by their preferred channel ([db8cfd8](https://github.com/Paladins-Inn/torg/commit/db8cfd847d1e2c84f241b170c786acc199a433ae))
* keep deleted operatives with their handler and end revoked roles in running sessions ([0674ade](https://github.com/Paladins-Inn/torg/commit/0674adeaa1b13235c2747f605857528c13e247f2))
* name operatives in Core Earth News only with the consent of their handler ([d375093](https://github.com/Paladins-Inn/torg/commit/d37509336781f097d7bff18846d9fde248445e9c))
* purge closed user profiles with one shared scheduled job ([2e1f7ee](https://github.com/Paladins-Inn/torg/commit/2e1f7eee418e4c5f11f7f620e4c3c3b0a02a931a))
* respect the consent for every link and send all consents again ([5caf11c](https://github.com/Paladins-Inn/torg/commit/5caf11c8d14b96ac3c2cee4446dc77e1d1b5b8bc))
* share the messages to users and the profile button, and own images by the user profile ([d28d738](https://github.com/Paladins-Inn/torg/commit/d28d738151f4bca15fad7a277dc932ce685da0c2))
* show uploaded images with their framing and confirm every action with a toast ([4d62624](https://github.com/Paladins-Inn/torg/commit/4d62624e16c9e7a7b42c84057ece0c3b8996553c))
* write every history entry from its event and never let it prevent an action ([3a2ff87](https://github.com/Paladins-Inn/torg/commit/3a2ff873029be44dba4a3947d8ed94f75b34add6))


### Bugfixes

* **a11y:** fix the high accessibility findings of the Torg Codex and the DCIS ([3c4dc41](https://github.com/Paladins-Inn/torg/commit/3c4dc41d6faba52e65aec6841a24b330cf6fe85a))
* **a11y:** fix the medium accessibility findings of the DCIS and the Torg Codex ([4a1b314](https://github.com/Paladins-Inn/torg/commit/4a1b31471d1cbccbf4d21a78b151f4461ecc2fa1))
* **a11y:** name the errors of the remaining forms at their fields ([c9568c3](https://github.com/Paladins-Inn/torg/commit/c9568c3e28fb545a961854518a7bfc32dda9ab0f))
* **core:** deliver no contract documents with the applications ([d8b01da](https://github.com/Paladins-Inn/torg/commit/d8b01da1cba29e59af8f8bcb5b1f8589cda239c9))
* **core:** keep a value typed while the frame of an image is built ([62c8aee](https://github.com/Paladins-Inn/torg/commit/62c8aee728420800411a5fad219d56fceffb7fe3))
* drop the unused event publication registry of Spring Modulith ([c0405d0](https://github.com/Paladins-Inn/torg/commit/c0405d05aa2538a10780af452dd9368173ba33ff))
* remove regular expressions with quadratic or recursive matching ([a5159b0](https://github.com/Paladins-Inn/torg/commit/a5159b0dacc190262593cc5f4eb7acae0d2cecd4))
* **security:** never remember the state of a profile from before its revocation ([518aefa](https://github.com/Paladins-Inn/torg/commit/518aefa242ee0e7b6e538c3efecb72f3fdee9f88))
* **security:** return to the page of origin after an OIDC login ([3ece510](https://github.com/Paladins-Inn/torg/commit/3ece510f5dc1a049b3bbca7a0d6631fcb7b8c68c))
* share the inbound Discord adapter and refuse forged timestamps ([140300b](https://github.com/Paladins-Inn/torg/commit/140300b3f4bca39c02a8b010c85a256efb502dfc))

## [3.1.1](https://github.com/Paladins-Inn/torg/compare/core/v3.1.0...core/v3.1.1) (2026-12-26)


### Bugfixes

* **dcis:** call decision points World History in the UI and show the History tab last ([731c98a](https://github.com/Paladins-Inn/torg/commit/731c98a947e582c1147ab29214f65e441c53e26d))

## [3.1.0](https://github.com/Paladins-Inn/torg/compare/core/v3.0.0...core/v3.1.0) (2026-12-26)


### Features

* **core:** extend torg-security with the opt-in rules of the DCIS ([b7da252](https://github.com/Paladins-Inn/torg/commit/b7da252649c8cfb0db047ff3f3825efa6252eff2))

## [3.0.0](https://github.com/Paladins-Inn/torg/compare/core/v2.0.0...core/v3.0.0) (2026-12-26)


### ⚠ BREAKING CHANGES

* **core,codex:** /admin/editors and /api/admin/editors are removed; editorial identities are user profiles and the editorial audit references torg_user_profile; the system information is maintained by admins (ROLE_ADMIN); the editorial context has no session of its own; deployments need the chart option encryption with a key.

### Features

* **core,codex:** shared user profiles, role synchronisation, and API keys in torg-security for the Torg Codex ([98aac27](https://github.com/Paladins-Inn/torg/commit/98aac27845198193485d74d4b9b183ee957d0be6))

## [2.0.0](https://github.com/Paladins-Inn/torg/compare/core/v1.1.0...core/v2.0.0) (2026-12-24)


### ⚠ BREAKING CHANGES

* **dcis:** a JUDGE can no longer delete missions; ORGA and ADMIN delete them as a soft delete.
* **core:** the default time zone torg.i18n.time-zone is UTC instead of Europe/Berlin.
* **dcis:** the user profile REST API (contract 2.0.0) no longer carries the version of a user profile.
* **dcis:** add arbitrations, decision points, API keys, system information, and time zones

### Features

* **codex:** include the time zone script and exclude /torg/js from language and request logs ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **codex:** run the use cases in transactions and provide factories as beans ([2c151cb](https://github.com/Paladins-Inn/torg/commit/2c151cb71782efe6c6d08c5bfb0dda527632ba0e))
* **codex:** show the system information in a bar and let the editor-in-chief maintain it ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **core:** add the Keycloak theme torganized-play for the realm of the Torg Codex and DCIS ([984664d](https://github.com/Paladins-Inn/torg/commit/984664d7540d339162a4577fe91bc14652432e34))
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
* **dcis:** make select boxes with more than 20 entries searchable ([e97ca25](https://github.com/Paladins-Inn/torg/commit/e97ca25672b721fbc89443b3a50be3eb7f63ccd4))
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
* **dcis:** hand the arbitrations of a judge over when an API key finds the role revoked ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** show a rejected manual history entry of missions, briefings, and debriefs instead of failing ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))


### Dependencies

* Bump the maven-minor-and-patch group with 3 updates ([#64](https://github.com/Paladins-Inn/torg/issues/64)) ([08596de](https://github.com/Paladins-Inn/torg/commit/08596de95308d81107f38e53109ed9cc88214455))
* update Spring Boot to 4.2.1 (Tomcat 11.0.30) ([f7b8925](https://github.com/Paladins-Inn/torg/commit/f7b8925d8581d58e0f40342e838ceaf698aed2a6))

## [1.1.0](https://github.com/Paladins-Inn/torg/compare/core/v1.0.0...core/v1.1.0) (2026-12-22)


### Features

* **core:** share file-based articles in torg-content with language variants ([01e8eae](https://github.com/Paladins-Inn/torg/commit/01e8eae135bc3ef805832e8a7e00bf13eef627da))
* **core:** share the legal texts of the Torg Platform and offer articles in several languages ([fc330c1](https://github.com/Paladins-Inn/torg/commit/fc330c190349735b746d142ec1141dff047ec288))
* **core:** show the note of an article in the accent colour of the theme ([a5a7ccd](https://github.com/Paladins-Inn/torg/commit/a5a7ccda93751c20cba6feee43f5500d7344e3b3))
* **dcis:** add lists with create buttons, the shared pager and tiles, role self-service, selectable missions by date, and title images ([f0c59de](https://github.com/Paladins-Inn/torg/commit/f0c59de6893668becac2e1e0efa96b5c473801b8))
* **dcis:** add missions, briefings, reports, user profiles, and cosm factions ([734a2d9](https://github.com/Paladins-Inn/torg/commit/734a2d915cbb0a9df0db9c0d8936a6172151d616))
* **dcis:** keep title images safe, send the faction switch to the list, and share the Codex pager ([bca425a](https://github.com/Paladins-Inn/torg/commit/bca425a7555b38501f68c868ded216a8cc43da26))
* **dcis:** log the profile ID instead of the user name and settle the deletion rules in the legal texts ([74a4b03](https://github.com/Paladins-Inn/torg/commit/74a4b03b0b3b81ee64c7d5bf60b65808173db51c))
* **dcis:** show the changelog written by release-please in the Torg Codex and the DCIS ([2867a59](https://github.com/Paladins-Inn/torg/commit/2867a5921c7d0a05d3cba66dca302720ad3ae6ea))


### Bugfixes

* **core:** write the aria-current attribute of the language link as a JTE attribute value ([cd9385d](https://github.com/Paladins-Inn/torg/commit/cd9385de400e1ffc678ea4e96f91967480dbcbd3))


### Dependencies

* bump the maven-minor-and-patch group with 15 updates ([#13](https://github.com/Paladins-Inn/torg/issues/13)) ([18eec88](https://github.com/Paladins-Inn/torg/commit/18eec88af8bbc9a88f0d23233057cb006c4162bc))

## [1.0.0](https://github.com/Paladins-Inn/torg/compare/core/v1.0.0-SNAPSHOT...core/v1.0.0) (2026-12-17)


### ⚠ BREAKING CHANGES

* modules and consumers build on torg-parent and import the BOMs; torg-root is no parent any more.
* the shared parent lives in spring-boot-starter-parent/ and no longer imports torg-root; modules that inherit it import the BOM themselves. Versions and module changelogs are no longer changed by hand.
* **core:** modules that inherit the shared parent reference version 5.0.0-SNAPSHOT instead of 4.2.0.

### Features

* **core:** the shared parent has a SemVer version of its own ([547aa3d](https://github.com/Paladins-Inn/torg/commit/547aa3d5e855f7e3b8041d84d601ca5f3ad08a97))
* **core:** version label for the changeset of torg-images ([bd4598f](https://github.com/Paladins-Inn/torg/commit/bd4598fa29679d4f32e3ddea5ff88b7a4b6bcd0c))


### Bugfixes

* **build:** always run install and deploy for modules restored from the build cache ([6b1adbf](https://github.com/Paladins-Inn/torg/commit/6b1adbf5bd7abdecd5fc76575a13130323ef684f))


### Build

* build parent torg-parent and BOMs for the release components ([4707b2b](https://github.com/Paladins-Inn/torg/commit/4707b2ba189a9e5bbc8b64634e22669892854496))
* release-please manages the versions of the release components ([138d138](https://github.com/Paladins-Inn/torg/commit/138d138c4de89ef3ce52312dff2f2c6f4557670b))

## 1.0.0 (Changes Recorded by Hand Before the Release Automation)

### Breaking Features

* `core-root` has the parent `torg-parent` instead of `torg-root` and a version of its own (ADR-048). The versions of
  its modules come from the new BOM `torg-core-bom`. Modules with Java sources run Checkstyle and the JaCoCo coverage
  gate as before; the plugin versions are now the ones of Spring Boot 4.2.

### Features

* New module `torg-observability` (ADR-022): the auto-configuration
  `TorgObservabilityAutoConfiguration` registers `SessionCorrelationFilter` (servlet filter order `-110`) in servlet
  applications with a Micrometer `Tracer`. It writes the log field `sessionId` to the MDC: the correlation id of the
  session (the `traceId` of its first request, stored in the session) or, without a session, the `traceId` of the
  request. A request without a trace gets a new trace with the span `http-request`. `SessionIdThreadLocalAccessor`
  hands `sessionId` over to worker threads through context propagation. The HTTP session id is never logged. The
  module has no dependency on a logging backend.
* `spring-boot-starter-parent` carries `spring-boot-starter-session-data-redis` (and its test starter) for an
  optional Redis session store (ADR-027). Applications exclude its auto-configuration in `application.yaml` and opt
  in per application.
* `spring-boot-starter-parent` carries Spring Cloud Stream with the RabbitMQ binder
  (`spring-cloud-starter-stream-rabbit`, tests: `spring-cloud-stream-test-binder`, Testcontainers RabbitMQ) for
  asynchronous messaging between the replicas of an application (ADR-003). Applications exclude the RabbitMQ and binder
  auto-configurations in `application.yaml` and opt in with a profile.

### Bugfixes

* Builds with an empty local repository, such as on a fresh CI runner, no longer fail with a `ClassCastException`
  (`BasicAuthCache` to `AuthCache`, Maven issue #1919). `spring-boot-starter-parent` loaded
  `spring-cloud-contract-maven-plugin` as a build extension, which brought its own Apache HttpClient into the class
  realms of Maven. The parent now binds the goals `generateTests`, `convert`, and `generateStubs` through an
  execution. The goals keep their phases, and the generated stubs do not change. This fault blocked the container
  workflows of `torg-codex` and `dcis` together with their version step (see the changelogs of `torg-codex` and
  `dcis` in their `articles/changelog.md`).
* `./mvnw clean install` now writes every module to `~/.m2/repository`, also a module that the build cache restores
  (ADR-036). Before, a restored module skipped `install:install` like all its other plugins. `~/.m2/repository`
  then kept an older JAR file or POM, and a build outside the reactor, such as the private repository `torg-data-closed`,
  used it. The cache entry itself was correct: after a resource file was deleted, the build restored the matching
  entry without the file, but `~/.m2/repository` still held the file. `.mvn/maven-build-cache-config.xml` now always
  runs `maven-install-plugin:install` and `maven-deploy-plugin:deploy` (`executionControl/runAlways`).

### Chores

* Local builds use the Maven Build Cache Extension 1.3.0 (`.mvn/extensions.xml`, ADR-036). A module with unchanged
  inputs is restored from `~/.m2/build-cache`; a change rebuilds the module and every module that depends on it. The
  cache stores only builds that ran `clean` and reuses no build that skipped tests, the JaCoCo gate, or Checkstyle.
  CI switches it off with `MAVEN_ARGS: -Dmaven.build.cache.enabled=false`. `CONTRIBUTING.md` describes the scoped
  build of each system and when the full build is required.
* Spring Cloud 2025.1.1 → 2026.0.0 (Spring Cloud Stream 5.1.0). The release train no longer contains Spring Cloud
  Contract: the parent imports `spring-cloud-contract-dependencies` 5.0.3 separately, and the contract plugin uses the
  same version (5.0.2 → 5.0.3) (ADR-039).
* The parent adds Jackson's Kotlin module (`tools.jackson.module:jackson-module-kotlin`, version from Spring Boot's
  Jackson BOM). Kotlin reaches the applications through the OTLP exporter of `spring-boot-starter-opentelemetry`
  (OkHttp is written in Kotlin); without the module Spring Cloud Function warned at every start. It adds
  `kotlin-reflect` and only affects Kotlin classes.
* The integration test of `torg-images` runs against PostgreSQL 19 (`postgres:19-alpine`) instead of 17.
* `spring-boot-starter-parent` carries the JaCoCo coverage gate: 100 % line, branch, and method coverage of unit and
  integration tests together, without precompiled JTE templates and MapStruct implementations (ADR-039).
