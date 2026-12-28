---
title: "Changelog"
id: 29b91164-0abb-4551-b007-539e84b80b56
---

All notable changes of the Delphi Council Information System. release-please writes the entries of each release from
the Conventional Commits (ADR-048). The entries up to the first automated release were written by hand.

## [5.0.0](https://github.com/Paladins-Inn/torg/compare/dcis/v4.1.0...dcis/v5.0.0) (2026-12-28)


### ⚠ BREAKING CHANGES

* **dcis:** the DCIS needs the Helm chart 4.0.0 with the profiles sso (client of the login, whose service account needs view-users, manage-users, and query-groups), encryption (torg.encryption with key id "local"), jdbc (postgres.injectEnvironment), and discord-bot. The properties dcis.encryption.*, dcis.api-keys.*, and dcis.keycloak-admin.*, the variables SSO_ADMIN_* and DCIS_ENCRYPTION_CURRENTKEY, and the config trees /etc/dcis/database, /etc/dcis/encryption, and /etc/dcis/sso are no longer read. Clients of /api/user-profile get the shared contract of torg-security at once (lower-case roles, new shape and operations; no deprecated old version). API keys of the first version (plain hash without key id) are refused; owners create new keys.
* **core,codex:** /admin/editors and /api/admin/editors are removed; editorial identities are user profiles and the editorial audit references torg_user_profile; the system information is maintained by admins (ROLE_ADMIN); the editorial context has no session of its own; deployments need the chart option encryption with a key.
* **codex,dcis:** deployments need the sso option of the microservice chart 4.0.0, Keycloak groups with full group paths in ID and access tokens, and an audience mapper of the client to itself (access token only). EDITORIAL_* variables, the config trees /etc/torg-codex/* and /etc/dcis/sso, the profile discord (now discord-bot), the API audience client, and UMA permissions are gone; groups outside the closed lists grant no role.
* **dcis:** a JUDGE can no longer delete missions; ORGA and ADMIN delete them as a soft delete.
* **core:** the default time zone torg.i18n.time-zone is UTC instead of Europe/Berlin.
* **dcis:** the user profile REST API (contract 2.0.0) no longer carries the version of a user profile.
* **dcis:** add arbitrations, decision points, API keys, system information, and time zones

### Features

* **codex,dcis:** editorial access with Keycloak groups and the SSO configuration of the Helm chart ([eeccb58](https://github.com/Paladins-Inn/torg/commit/eeccb58f7e21bc4318419913636398527733e49f))
* **codex,dcis:** end the Keycloak session on logout ([91d253f](https://github.com/Paladins-Inn/torg/commit/91d253f468929ebf34f20ad795d0e05a9edc8e4d))
* **codex:** include the time zone script and exclude /torg/js from language and request logs ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **codex:** run the use cases in transactions and provide factories as beans ([2c151cb](https://github.com/Paladins-Inn/torg/commit/2c151cb71782efe6c6d08c5bfb0dda527632ba0e))
* **codex:** show the system information in a bar and let the editor-in-chief maintain it ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **codex:** switch the language of the articles in the Torg Codex and add a German imprint ([64168c6](https://github.com/Paladins-Inn/torg/commit/64168c69379eba6b8b88182c6e4f8b075127e54b))
* **core,codex:** shared user profiles, role synchronisation, and API keys in torg-security for the Torg Codex ([98aac27](https://github.com/Paladins-Inn/torg/commit/98aac27845198193485d74d4b9b183ee957d0be6))
* **core:** add time zone resolution and date, time, and period functions to torg-i18n ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **core:** fail the start without a delivery channel if torg.notifications.require-channel is set ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **core:** name the author of system information written through the REST API by the user profile ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **core:** route read-only database access to the read-only pool with torg-persistence ([6f1bf88](https://github.com/Paladins-Inn/torg/commit/6f1bf8840d55ef13a8d17a7fcfc314c016af37af))
* **core:** share an accessible image field with safe import and non-destructive framing ([d7fea49](https://github.com/Paladins-Inn/torg/commit/d7fea490b990c90e1fd520ed50fb3c2e6fc40337))
* **core:** share file-based articles in torg-content with language variants ([01e8eae](https://github.com/Paladins-Inn/torg/commit/01e8eae135bc3ef805832e8a7e00bf13eef627da))
* **core:** share the legal texts of the Torg Platform and offer articles in several languages ([fc330c1](https://github.com/Paladins-Inn/torg/commit/fc330c190349735b746d142ec1141dff047ec288))
* **core:** share the system information of the admins as a core function of torg-content ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **core:** show the note of an article in the accent colour of the theme ([a5a7ccd](https://github.com/Paladins-Inn/torg/commit/a5a7ccda93751c20cba6feee43f5500d7344e3b3))
* **core:** store the author of the system information and fail the start clearly without a mail host ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** add a public home page with the open briefings and active notes to operatives ([ab1bebc](https://github.com/Paladins-Inn/torg/commit/ab1bebc978b479a9b15cd610c79387407bb96cda))
* **dcis:** add arbitrations with automatic judge assignment, parties, blocklists, a REST API, and a web UI ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** add arbitrations, decision points, API keys, system information, and time zones ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** add decision points of the campaign with ratings, faction XP accounts, and pie charts ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** add factions with a slug ([a8a57d5](https://github.com/Paladins-Inn/torg/commit/a8a57d55e27c6ed7b17b5a0fb49b687afbfd56ac))
* **dcis:** add lists with create buttons, the shared pager and tiles, role self-service, selectable missions by date, and title images ([f0c59de](https://github.com/Paladins-Inn/torg/commit/f0c59de6893668becac2e1e0efa96b5c473801b8))
* **dcis:** add missions, briefings, reports, user profiles, and cosm factions ([734a2d9](https://github.com/Paladins-Inn/torg/commit/734a2d915cbb0a9df0db9c0d8936a6172151d616))
* **dcis:** add the Commander and Handler tabs and the commander factions to the user profile ([89df9a9](https://github.com/Paladins-Inn/torg/commit/89df9a91d3ea9eef43906dbe548f70aad2fe884d))
* **dcis:** add the history of operatives and take the faction out of the URLs ([6485b3c](https://github.com/Paladins-Inn/torg/commit/6485b3c5b9cf87ef4c9a8bf1b504df764a26a59e))
* **dcis:** add the observability of the Torg Codex to the DCIS and drop the OTLP tracing key ([e4e22bc](https://github.com/Paladins-Inn/torg/commit/e4e22bcc1e059886b30093eb01d33e692a76190f))
* **dcis:** align connection-fetch, Jackson enums, health details, and actuator endpoints with the Torg Codex ([ee09ce0](https://github.com/Paladins-Inn/torg/commit/ee09ce069ec6f23fd47dfd7260e989b8faf90c6d))
* **dcis:** align the design with the Torg Codex and rework operative pages ([34166de](https://github.com/Paladins-Inn/torg/commit/34166deff0aa6cf6f6cdefa4486ff5ea793b58c2))
* **dcis:** assign owners to operatives without owner and show the owner to judges ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** colour the theme with the cosm of the selected faction ([4a71298](https://github.com/Paladins-Inn/torg/commit/4a712981b6cb832f8d15c57df8768132bb2025cc))
* **dcis:** give factions a logo, a favicon, and a symbol image and reference images in articles ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** keep title images safe, send the faction switch to the list, and share the Codex pager ([bca425a](https://github.com/Paladins-Inn/torg/commit/bca425a7555b38501f68c868ded216a8cc43da26))
* **dcis:** label operative and faction IDs "ID" and show the faction ID next to the title ([ae2c2ea](https://github.com/Paladins-Inn/torg/commit/ae2c2eaadb08ce76d49c5fb9e6afb123df11afef))
* **dcis:** let ORGA and ADMIN delete missions as a soft delete and add the missions REST API ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** let the owner and the commander approve each other's registrations ([d1c240a](https://github.com/Paladins-Inn/torg/commit/d1c240a96275b35ca055942a0e91594312cfcb50))
* **dcis:** link the changelog in the footer of the DCIS and the Torg Codex ([911da02](https://github.com/Paladins-Inn/torg/commit/911da02fde6dd0d89dac928c90cda798aa9bafb4))
* **dcis:** log the profile ID instead of the user name and settle the deletion rules in the legal texts ([74a4b03](https://github.com/Paladins-Inn/torg/commit/74a4b03b0b3b81ee64c7d5bf60b65808173db51c))
* **dcis:** make select boxes with more than 20 entries searchable ([e97ca25](https://github.com/Paladins-Inn/torg/commit/e97ca25672b721fbc89443b3a50be3eb7f63ccd4))
* **dcis:** make the status page of the footer configurable ([93b96b6](https://github.com/Paladins-Inn/torg/commit/93b96b638714c26e213b0a1067e9e1e199f7c47b))
* **dcis:** note a blacklisted presiding judge in the arbitration history as a private entry ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** notify the users of arbitrations by Discord and email ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** opt-in Redis session store and RabbitMQ profiles like the Torg Codex ([c212d6f](https://github.com/Paladins-Inn/torg/commit/c212d6f9af7882aa76eba174cb175375d41f2905))
* **dcis:** profiles, roles, and API keys of the DCIS from torg-security ([39f053a](https://github.com/Paladins-Inn/torg/commit/39f053ab8969ddf58606ab9d769fdd65d0f36e51))
* **dcis:** publish the privacy policy and the terms of service as articles of the DCIS and the Torg Codex ([48fa466](https://github.com/Paladins-Inn/torg/commit/48fa466c91f0e88522aa2fbe3a7b34fb5a50062f))
* **dcis:** publish user profile events and notify arbitration parties on conclusion and deletion ([4431349](https://github.com/Paladins-Inn/torg/commit/443134991e4dc78b173fb6b8a78cbe445813e29a))
* **dcis:** purge closed user profiles and complete the events and notifications ([7e42f6a](https://github.com/Paladins-Inn/torg/commit/7e42f6a4708b8d7f67f64342969591e44606ecff))
* **dcis:** reactivate retired operatives ([01bd1e5](https://github.com/Paladins-Inn/torg/commit/01bd1e5ac8e39013bf8f86127b533b961e5d8c64))
* **dcis:** rebuild the sidebar, add one live region, and show a missing object in place ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** refuse deleting missions for every role and align docs and operations ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** remove the version from the user profile REST API ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** run the use cases in transactions decided from their driving ports ([efac8ee](https://github.com/Paladins-Inn/torg/commit/efac8ee232cc0c6c30350c59c91ae11574afe6c8))
* **dcis:** share the cosm badge colours between the Torg Codex and the DCIS and hide slugs in the faction list ([2ef33ab](https://github.com/Paladins-Inn/torg/commit/2ef33ab32ba641a5e0be66ade7788a4d50445d12))
* **dcis:** show notifications as toasts and lead a missing page back to the last page ([695998a](https://github.com/Paladins-Inn/torg/commit/695998a15d2149f05f647716d93d220235f2e088))
* **dcis:** show the changelog written by release-please in the Torg Codex and the DCIS ([2867a59](https://github.com/Paladins-Inn/torg/commit/2867a5921c7d0a05d3cba66dca302720ad3ae6ea))
* **dcis:** show the decision points on a timeline and serve them below /history ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** show the personal ratings of operatives to their handlers and start arbitrations from the personnel file ([7bdcbbc](https://github.com/Paladins-Inn/torg/commit/7bdcbbc6d1e33ec6f55f820196a831addf112b2c))
* **dcis:** show the system information bar and maintain it in an admin menu ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** show times in the time zone of the user and add date, time, zone, and period inputs ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** sign in to the REST API with API keys with roles, maximum lifetimes, and a rate limit ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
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
* address the security and reliability findings of SonarCloud ([0460e35](https://github.com/Paladins-Inn/torg/commit/0460e350505c03db476ec0a2255c7920474bfe9a))
* **core:** keep a value typed while the frame of an image is built ([62c8aee](https://github.com/Paladins-Inn/torg/commit/62c8aee728420800411a5fad219d56fceffb7fe3))
* **dcis:** address German visitors formally in the login hint and the login notice ([f752777](https://github.com/Paladins-Inn/torg/commit/f7527777aeeee30147256aab6457916af4f7d71e))
* **dcis:** call decision points World History in the UI and show the History tab last ([731c98a](https://github.com/Paladins-Inn/torg/commit/731c98a947e582c1147ab29214f65e441c53e26d))
* **dcis:** dcis uses the test data of its own version ([42b1d7c](https://github.com/Paladins-Inn/torg/commit/42b1d7c570bea2985963242e08bb44e1ba3336d1))
* **dcis:** follow the cosm colour in links, buttons, and pager, and fix contrast and footer wrapping ([d8c0db4](https://github.com/Paladins-Inn/torg/commit/d8c0db4c45a957faf418209d35b94079620e3ead))
* **dcis:** give the caller only the report he may read after a consent ([b55baad](https://github.com/Paladins-Inn/torg/commit/b55baadd6c67dac8fd39829ea742ba3eee7734fb))
* **dcis:** hand the arbitrations of a judge over when an API key finds the role revoked ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** keep the caches local so the Redis profile does not break every cached request ([a866eaa](https://github.com/Paladins-Inn/torg/commit/a866eaad18ac143d280ce89dba9734478adb957a))
* **dcis:** keep the framing of an image that the form did not preview ([d4e9eac](https://github.com/Paladins-Inn/torg/commit/d4e9eaca688c95d6eb1d699ef82a2fbb07a22c64))
* **dcis:** label the imprint link "Imprint" in the English footer ([7824ce9](https://github.com/Paladins-Inn/torg/commit/7824ce9a9bb99025a27ec5859186f083251715e0))
* **dcis:** let no manual history entry outlive the deletion of its operative ([ccd65a1](https://github.com/Paladins-Inn/torg/commit/ccd65a171a9550bdcc695fd2e36e018a096f4648))
* **dcis:** rate debriefs with failures too, on one success level ([cd5da8f](https://github.com/Paladins-Inn/torg/commit/cd5da8f606be3e917e570a3859d2993e798a875c))
* **dcis:** register /link with the Spanish locales that Discord knows ([c76962d](https://github.com/Paladins-Inn/torg/commit/c76962d96c9e0ea4019e592a8292056815542f7f))
* **dcis:** show a duplicate operative name as form error at the name field ([1b39c15](https://github.com/Paladins-Inn/torg/commit/1b39c15bc0303ff8b6517f832b9dc57215af0cb4))
* **dcis:** show a rejected manual history entry of missions, briefings, and debriefs instead of failing ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** treat every spelling of an uploaded image URL as the same image ([aab28db](https://github.com/Paladins-Inn/torg/commit/aab28db1eef29b5bea8b82ae746fa91cbd6a164f))
* **dcis:** trim the role group parent without nullable string helpers ([6550acc](https://github.com/Paladins-Inn/torg/commit/6550accf551dfdf0e588258d6943705fe361b7ab))
* make the full build pass: utility class constructors, line length, and tests that pin old text ([d54b082](https://github.com/Paladins-Inn/torg/commit/d54b0829af0287b9f3b3a02f02ec7ba728bbfbb5))
* remove regular expressions with quadratic or recursive matching ([a5159b0](https://github.com/Paladins-Inn/torg/commit/a5159b0dacc190262593cc5f4eb7acae0d2cecd4))
* **security:** return to the page of origin after an OIDC login ([3ece510](https://github.com/Paladins-Inn/torg/commit/3ece510f5dc1a049b3bbca7a0d6631fcb7b8c68c))
* share the inbound Discord adapter and refuse forged timestamps ([140300b](https://github.com/Paladins-Inn/torg/commit/140300b3f4bca39c02a8b010c85a256efb502dfc))


### Dependencies

* application images use eclipse-temurin:25-jre-alpine instead of Amazon Corretto ([2bcd41e](https://github.com/Paladins-Inn/torg/commit/2bcd41ebe262e95fa314a345878bd59aeabcd907))
* bump the maven-minor-and-patch group with 15 updates ([#13](https://github.com/Paladins-Inn/torg/issues/13)) ([18eec88](https://github.com/Paladins-Inn/torg/commit/18eec88af8bbc9a88f0d23233057cb006c4162bc))
* update htmx from 2.0.8 to 4.0.2 ([d0755db](https://github.com/Paladins-Inn/torg/commit/d0755dbda4e75c5fe11b83cf57e0bb0cd2d04d57))
* update Spring Boot to 4.2.1 (Tomcat 11.0.30) ([f7b8925](https://github.com/Paladins-Inn/torg/commit/f7b8925d8581d58e0f40342e838ceaf698aed2a6))
* use the new releases of the dependencies ([4dbbb21](https://github.com/Paladins-Inn/torg/commit/4dbbb2127be803697329e3598225d71477393e6c))
* use the new releases of the dependencies ([40f8938](https://github.com/Paladins-Inn/torg/commit/40f8938cc3f5aeb30c2578edb4b72f262c0e7663))
* use the new releases of the dependencies ([7b19a8d](https://github.com/Paladins-Inn/torg/commit/7b19a8d768bfe83499bf403990a5f5e88513786e))

## [4.1.0](https://github.com/Paladins-Inn/torg/compare/dcis/v4.0.1...dcis/v4.1.0) (2026-12-28)


### Features

* **core:** share an accessible image field with safe import and non-destructive framing ([d7fea49](https://github.com/Paladins-Inn/torg/commit/d7fea490b990c90e1fd520ed50fb3c2e6fc40337))
* **dcis:** make the status page of the footer configurable ([93b96b6](https://github.com/Paladins-Inn/torg/commit/93b96b638714c26e213b0a1067e9e1e199f7c47b))
* **dcis:** publish user profile events and notify arbitration parties on conclusion and deletion ([4431349](https://github.com/Paladins-Inn/torg/commit/443134991e4dc78b173fb6b8a78cbe445813e29a))
* **dcis:** purge closed user profiles and complete the events and notifications ([7e42f6a](https://github.com/Paladins-Inn/torg/commit/7e42f6a4708b8d7f67f64342969591e44606ecff))
* **dcis:** show the personal ratings of operatives to their handlers and start arbitrations from the personnel file ([7bdcbbc](https://github.com/Paladins-Inn/torg/commit/7bdcbbc6d1e33ec6f55f820196a831addf112b2c))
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
* **core:** keep a value typed while the frame of an image is built ([62c8aee](https://github.com/Paladins-Inn/torg/commit/62c8aee728420800411a5fad219d56fceffb7fe3))
* **dcis:** keep the framing of an image that the form did not preview ([d4e9eac](https://github.com/Paladins-Inn/torg/commit/d4e9eaca688c95d6eb1d699ef82a2fbb07a22c64))
* **dcis:** let no manual history entry outlive the deletion of its operative ([ccd65a1](https://github.com/Paladins-Inn/torg/commit/ccd65a171a9550bdcc695fd2e36e018a096f4648))
* remove regular expressions with quadratic or recursive matching ([a5159b0](https://github.com/Paladins-Inn/torg/commit/a5159b0dacc190262593cc5f4eb7acae0d2cecd4))
* **security:** return to the page of origin after an OIDC login ([3ece510](https://github.com/Paladins-Inn/torg/commit/3ece510f5dc1a049b3bbca7a0d6631fcb7b8c68c))
* share the inbound Discord adapter and refuse forged timestamps ([140300b](https://github.com/Paladins-Inn/torg/commit/140300b3f4bca39c02a8b010c85a256efb502dfc))


### Dependencies

* use the new releases of the dependencies ([4dbbb21](https://github.com/Paladins-Inn/torg/commit/4dbbb2127be803697329e3598225d71477393e6c))
* use the new releases of the dependencies ([40f8938](https://github.com/Paladins-Inn/torg/commit/40f8938cc3f5aeb30c2578edb4b72f262c0e7663))
* use the new releases of the dependencies ([7b19a8d](https://github.com/Paladins-Inn/torg/commit/7b19a8d768bfe83499bf403990a5f5e88513786e))

## [4.0.1](https://github.com/Paladins-Inn/torg/compare/dcis/v4.0.0...dcis/v4.0.1) (2026-12-26)


### Bugfixes

* **dcis:** call decision points World History in the UI and show the History tab last ([731c98a](https://github.com/Paladins-Inn/torg/commit/731c98a947e582c1147ab29214f65e441c53e26d))
* **dcis:** rate debriefs with failures too, on one success level ([cd5da8f](https://github.com/Paladins-Inn/torg/commit/cd5da8f606be3e917e570a3859d2993e798a875c))
* **dcis:** register /link with the Spanish locales that Discord knows ([c76962d](https://github.com/Paladins-Inn/torg/commit/c76962d96c9e0ea4019e592a8292056815542f7f))

## [4.0.0](https://github.com/Paladins-Inn/torg/compare/dcis/v3.0.0...dcis/v4.0.0) (2026-12-26)


### ⚠ BREAKING CHANGES

* **dcis:** the DCIS needs the Helm chart 4.0.0 with the profiles sso (client of the login, whose service account needs view-users, manage-users, and query-groups), encryption (torg.encryption with key id "local"), jdbc (postgres.injectEnvironment), and discord-bot. The properties dcis.encryption.*, dcis.api-keys.*, and dcis.keycloak-admin.*, the variables SSO_ADMIN_* and DCIS_ENCRYPTION_CURRENTKEY, and the config trees /etc/dcis/database, /etc/dcis/encryption, and /etc/dcis/sso are no longer read. Clients of /api/user-profile get the shared contract of torg-security at once (lower-case roles, new shape and operations; no deprecated old version). API keys of the first version (plain hash without key id) are refused; owners create new keys.
* **core,codex:** /admin/editors and /api/admin/editors are removed; editorial identities are user profiles and the editorial audit references torg_user_profile; the system information is maintained by admins (ROLE_ADMIN); the editorial context has no session of its own; deployments need the chart option encryption with a key.
* **codex,dcis:** deployments need the sso option of the microservice chart 4.0.0, Keycloak groups with full group paths in ID and access tokens, and an audience mapper of the client to itself (access token only). EDITORIAL_* variables, the config trees /etc/torg-codex/* and /etc/dcis/sso, the profile discord (now discord-bot), the API audience client, and UMA permissions are gone; groups outside the closed lists grant no role.

### Features

* **codex,dcis:** editorial access with Keycloak groups and the SSO configuration of the Helm chart ([eeccb58](https://github.com/Paladins-Inn/torg/commit/eeccb58f7e21bc4318419913636398527733e49f))
* **codex,dcis:** end the Keycloak session on logout ([91d253f](https://github.com/Paladins-Inn/torg/commit/91d253f468929ebf34f20ad795d0e05a9edc8e4d))
* **core,codex:** shared user profiles, role synchronisation, and API keys in torg-security for the Torg Codex ([98aac27](https://github.com/Paladins-Inn/torg/commit/98aac27845198193485d74d4b9b183ee957d0be6))
* **dcis:** profiles, roles, and API keys of the DCIS from torg-security ([39f053a](https://github.com/Paladins-Inn/torg/commit/39f053ab8969ddf58606ab9d769fdd65d0f36e51))

## [3.0.0](https://github.com/Paladins-Inn/torg/compare/dcis/v2.1.0...dcis/v3.0.0) (2026-12-24)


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
* **dcis:** add a public home page with the open briefings and active notes to operatives ([ab1bebc](https://github.com/Paladins-Inn/torg/commit/ab1bebc978b479a9b15cd610c79387407bb96cda))
* **dcis:** add arbitrations with automatic judge assignment, parties, blocklists, a REST API, and a web UI ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** add arbitrations, decision points, API keys, system information, and time zones ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** add decision points of the campaign with ratings, faction XP accounts, and pie charts ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** align connection-fetch, Jackson enums, health details, and actuator endpoints with the Torg Codex ([ee09ce0](https://github.com/Paladins-Inn/torg/commit/ee09ce069ec6f23fd47dfd7260e989b8faf90c6d))
* **dcis:** assign owners to operatives without owner and show the owner to judges ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** give factions a logo, a favicon, and a symbol image and reference images in articles ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** let ORGA and ADMIN delete missions as a soft delete and add the missions REST API ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** let the owner and the commander approve each other's registrations ([d1c240a](https://github.com/Paladins-Inn/torg/commit/d1c240a96275b35ca055942a0e91594312cfcb50))
* **dcis:** make select boxes with more than 20 entries searchable ([e97ca25](https://github.com/Paladins-Inn/torg/commit/e97ca25672b721fbc89443b3a50be3eb7f63ccd4))
* **dcis:** note a blacklisted presiding judge in the arbitration history as a private entry ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** notify the users of arbitrations by Discord and email ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** opt-in Redis session store and RabbitMQ profiles like the Torg Codex ([c212d6f](https://github.com/Paladins-Inn/torg/commit/c212d6f9af7882aa76eba174cb175375d41f2905))
* **dcis:** reactivate retired operatives ([01bd1e5](https://github.com/Paladins-Inn/torg/commit/01bd1e5ac8e39013bf8f86127b533b961e5d8c64))
* **dcis:** rebuild the sidebar, add one live region, and show a missing object in place ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** refuse deleting missions for every role and align docs and operations ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** remove the version from the user profile REST API ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** run the use cases in transactions decided from their driving ports ([efac8ee](https://github.com/Paladins-Inn/torg/commit/efac8ee232cc0c6c30350c59c91ae11574afe6c8))
* **dcis:** show notifications as toasts and lead a missing page back to the last page ([695998a](https://github.com/Paladins-Inn/torg/commit/695998a15d2149f05f647716d93d220235f2e088))
* **dcis:** show the decision points on a timeline and serve them below /history ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** show the system information bar and maintain it in an admin menu ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** show times in the time zone of the user and add date, time, zone, and period inputs ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** sign in to the REST API with API keys with roles, maximum lifetimes, and a rate limit ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))


### Bugfixes

* address the security and reliability findings of SonarCloud ([0460e35](https://github.com/Paladins-Inn/torg/commit/0460e350505c03db476ec0a2255c7920474bfe9a))
* **dcis:** address German visitors formally in the login hint and the login notice ([f752777](https://github.com/Paladins-Inn/torg/commit/f7527777aeeee30147256aab6457916af4f7d71e))
* **dcis:** give the caller only the report he may read after a consent ([b55baad](https://github.com/Paladins-Inn/torg/commit/b55baadd6c67dac8fd39829ea742ba3eee7734fb))
* **dcis:** hand the arbitrations of a judge over when an API key finds the role revoked ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** keep the caches local so the Redis profile does not break every cached request ([a866eaa](https://github.com/Paladins-Inn/torg/commit/a866eaad18ac143d280ce89dba9734478adb957a))
* **dcis:** label the imprint link "Imprint" in the English footer ([7824ce9](https://github.com/Paladins-Inn/torg/commit/7824ce9a9bb99025a27ec5859186f083251715e0))
* **dcis:** show a duplicate operative name as form error at the name field ([1b39c15](https://github.com/Paladins-Inn/torg/commit/1b39c15bc0303ff8b6517f832b9dc57215af0cb4))
* **dcis:** show a rejected manual history entry of missions, briefings, and debriefs instead of failing ([5021033](https://github.com/Paladins-Inn/torg/commit/5021033ea63585b042d60691678631b186fe7303))
* **dcis:** trim the role group parent without nullable string helpers ([6550acc](https://github.com/Paladins-Inn/torg/commit/6550accf551dfdf0e588258d6943705fe361b7ab))


### Dependencies

* update htmx from 2.0.8 to 4.0.2 ([d0755db](https://github.com/Paladins-Inn/torg/commit/d0755dbda4e75c5fe11b83cf57e0bb0cd2d04d57))
* update Spring Boot to 4.2.1 (Tomcat 11.0.30) ([f7b8925](https://github.com/Paladins-Inn/torg/commit/f7b8925d8581d58e0f40342e838ceaf698aed2a6))

## [2.1.0](https://github.com/Paladins-Inn/torg/compare/dcis/v2.0.0...dcis/v2.1.0) (2026-12-22)


### Features

* **codex:** switch the language of the articles in the Torg Codex and add a German imprint ([64168c6](https://github.com/Paladins-Inn/torg/commit/64168c69379eba6b8b88182c6e4f8b075127e54b))
* **core:** share file-based articles in torg-content with language variants ([01e8eae](https://github.com/Paladins-Inn/torg/commit/01e8eae135bc3ef805832e8a7e00bf13eef627da))
* **core:** share the legal texts of the Torg Platform and offer articles in several languages ([fc330c1](https://github.com/Paladins-Inn/torg/commit/fc330c190349735b746d142ec1141dff047ec288))
* **core:** show the note of an article in the accent colour of the theme ([a5a7ccd](https://github.com/Paladins-Inn/torg/commit/a5a7ccda93751c20cba6feee43f5500d7344e3b3))
* **dcis:** add factions with a slug ([a8a57d5](https://github.com/Paladins-Inn/torg/commit/a8a57d55e27c6ed7b17b5a0fb49b687afbfd56ac))
* **dcis:** add lists with create buttons, the shared pager and tiles, role self-service, selectable missions by date, and title images ([f0c59de](https://github.com/Paladins-Inn/torg/commit/f0c59de6893668becac2e1e0efa96b5c473801b8))
* **dcis:** add missions, briefings, reports, user profiles, and cosm factions ([734a2d9](https://github.com/Paladins-Inn/torg/commit/734a2d915cbb0a9df0db9c0d8936a6172151d616))
* **dcis:** add the Commander and Handler tabs and the commander factions to the user profile ([89df9a9](https://github.com/Paladins-Inn/torg/commit/89df9a91d3ea9eef43906dbe548f70aad2fe884d))
* **dcis:** add the history of operatives and take the faction out of the URLs ([6485b3c](https://github.com/Paladins-Inn/torg/commit/6485b3c5b9cf87ef4c9a8bf1b504df764a26a59e))
* **dcis:** add the observability of the Torg Codex to the DCIS and drop the OTLP tracing key ([e4e22bc](https://github.com/Paladins-Inn/torg/commit/e4e22bcc1e059886b30093eb01d33e692a76190f))
* **dcis:** align the design with the Torg Codex and rework operative pages ([34166de](https://github.com/Paladins-Inn/torg/commit/34166deff0aa6cf6f6cdefa4486ff5ea793b58c2))
* **dcis:** colour the theme with the cosm of the selected faction ([4a71298](https://github.com/Paladins-Inn/torg/commit/4a712981b6cb832f8d15c57df8768132bb2025cc))
* **dcis:** keep title images safe, send the faction switch to the list, and share the Codex pager ([bca425a](https://github.com/Paladins-Inn/torg/commit/bca425a7555b38501f68c868ded216a8cc43da26))
* **dcis:** label operative and faction IDs "ID" and show the faction ID next to the title ([ae2c2ea](https://github.com/Paladins-Inn/torg/commit/ae2c2eaadb08ce76d49c5fb9e6afb123df11afef))
* **dcis:** link the changelog in the footer of the DCIS and the Torg Codex ([911da02](https://github.com/Paladins-Inn/torg/commit/911da02fde6dd0d89dac928c90cda798aa9bafb4))
* **dcis:** log the profile ID instead of the user name and settle the deletion rules in the legal texts ([74a4b03](https://github.com/Paladins-Inn/torg/commit/74a4b03b0b3b81ee64c7d5bf60b65808173db51c))
* **dcis:** publish the privacy policy and the terms of service as articles of the DCIS and the Torg Codex ([48fa466](https://github.com/Paladins-Inn/torg/commit/48fa466c91f0e88522aa2fbe3a7b34fb5a50062f))
* **dcis:** share the cosm badge colours between the Torg Codex and the DCIS and hide slugs in the faction list ([2ef33ab](https://github.com/Paladins-Inn/torg/commit/2ef33ab32ba641a5e0be66ade7788a4d50445d12))
* **dcis:** show the changelog written by release-please in the Torg Codex and the DCIS ([2867a59](https://github.com/Paladins-Inn/torg/commit/2867a5921c7d0a05d3cba66dca302720ad3ae6ea))


### Bugfixes

* **dcis:** follow the cosm colour in links, buttons, and pager, and fix contrast and footer wrapping ([d8c0db4](https://github.com/Paladins-Inn/torg/commit/d8c0db4c45a957faf418209d35b94079620e3ead))
* **dcis:** treat every spelling of an uploaded image URL as the same image ([aab28db](https://github.com/Paladins-Inn/torg/commit/aab28db1eef29b5bea8b82ae746fa91cbd6a164f))
* make the full build pass: utility class constructors, line length, and tests that pin old text ([d54b082](https://github.com/Paladins-Inn/torg/commit/d54b0829af0287b9f3b3a02f02ec7ba728bbfbb5))


### Dependencies

* bump the maven-minor-and-patch group with 15 updates ([#13](https://github.com/Paladins-Inn/torg/issues/13)) ([18eec88](https://github.com/Paladins-Inn/torg/commit/18eec88af8bbc9a88f0d23233057cb006c4162bc))

## [2.0.0](https://github.com/Paladins-Inn/torg/compare/dcis/v2.0.0-SNAPSHOT...dcis/v2.0.0) (2026-12-17)


### ⚠ BREAKING CHANGES

* **dcis:** the database updater needs LIQUIBASE_DEFAULT_SCHEMA=dcis and an existing schema dcis; local databases with tables in public are set up anew.
* modules and consumers build on torg-parent and import the BOMs; torg-root is no parent any more.
* the shared parent lives in spring-boot-starter-parent/ and no longer imports torg-root; modules that inherit it import the BOM themselves. Versions and module changelogs are no longer changed by hand.
* **core:** modules that inherit the shared parent reference version 5.0.0-SNAPSHOT instead of 4.2.0.

### Features

* **core:** the shared parent has a SemVer version of its own ([547aa3d](https://github.com/Paladins-Inn/torg/commit/547aa3d5e855f7e3b8041d84d601ca5f3ad08a97))
* **dcis:** all database objects of DCIS live in the schema dcis ([5d5ce05](https://github.com/Paladins-Inn/torg/commit/5d5ce05d1c7465012d8f8431b225a780a869a576))


### Bugfixes

* **build:** always run install and deploy for modules restored from the build cache ([6b1adbf](https://github.com/Paladins-Inn/torg/commit/6b1adbf5bd7abdecd5fc76575a13130323ef684f))
* **dcis:** dcis uses the test data of its own version ([42b1d7c](https://github.com/Paladins-Inn/torg/commit/42b1d7c570bea2985963242e08bb44e1ba3336d1))


### Dependencies

* application images use eclipse-temurin:25-jre-alpine instead of Amazon Corretto ([2bcd41e](https://github.com/Paladins-Inn/torg/commit/2bcd41ebe262e95fa314a345878bd59aeabcd907))


### Build

* build parent torg-parent and BOMs for the release components ([4707b2b](https://github.com/Paladins-Inn/torg/commit/4707b2ba189a9e5bbc8b64634e22669892854496))
* release-please manages the versions of the release components ([138d138](https://github.com/Paladins-Inn/torg/commit/138d138c4de89ef3ce52312dff2f2c6f4557670b))

## 2.0.0 (Changes Recorded by Hand Before the Release Automation)

### Breaking Features

* `dcis-root` has the parent `torg-parent` instead of `torg-root` (ADR-048). The versions of its modules come from the
  new BOM `dcis-bom`, the versions of the core and Torg Codex modules from `torg-core-bom` and `codex-bom` in the
  versions `core.version` and `codex.version`. `dcis` imports the three BOMs instead of `torg-root`. Every module runs
  the JaCoCo coverage gate and Failsafe, as `dcis` does. `dcis` now runs Checkstyle too, and its findings are fixed.

* The application `dcis` no longer migrates the database at startup (ADR-047): `liquibase-core` left its runtime
  classpath, and `application.yaml` has no `spring.liquibase` properties. The database updater applies the schema
  before every rollout. The master `db/changelog/dcis-app.changelog-master.yaml` of the application is gone; its
  content (the DCIS changelogs plus the changelog of `torg-images`) is now the schema master
  `db/changelog/dcis-schema.changelog-master.yaml` in `dcis-data`. The file names of all changesets stay unchanged
  (`db/changelog/...`), so existing databases apply nothing again.

### Features

* New module `dcis-data-test` with synthetic test data (four invented operatives of two invented players) and the
  test master `db/changelog/dcis-test.changelog-master.yaml` (schema first, data at the end). Other modules use it
  in test scope only. It brings an order guard, a changelog guard, and a scope check.
* New module `dcis-data-open` for open data, which is empty for now: the open master
  `db/changelog/dcis-open.changelog-master.yaml`, an order guard, a changelog guard, a scope check, and the
  Dockerfile of the data image `dcis-data-open` (`FROM scratch`, `/data/db/...`, `/data/torg-data.yaml`, OCI label
  `de.paladins-inn.torg.schema-versions` from the Maven property `torg.data.schema-versions`).
* `dcis-data` has a Dockerfile for the schema image `dcis-data-schema` (`FROM scratch`, `/schema/db/...`,
  `/schema/lib/dcis-data.jar`). Maven assembles its build context in `target/image`.

* Log field `sessionId` from the core module `torg-observability` (ADR-022): every log line of
  a request carries the correlation id of the session (the `traceId` of its first request) or, without a session, the
  `traceId` of the request. Support finds all log lines of one user session; the HTTP session id is never logged.

### Bugfixes

* The GitHub workflow `dcis-container.yml` has failed since 2026-12-15 before its build. The following faults are
  fixed:
  * The version step evaluated `dcis-root/dcis/pom.xml` outside the Maven reactor, where Maven cannot resolve the
    imported bill of materials (BOM) `torg-root`. The step now evaluates the version inside the reactor.
  * On a runner with an empty local repository, Maven failed with a `ClassCastException`, because
    `spring-cloud-contract-maven-plugin` was a build extension. The shared parent now binds its goals without the
    extension (see `core-root/CHANGELOG.md`).
  * The build job uploaded `dcis.jar`, but the build produces `app.jar`. The job now uploads `app.jar`.
  * The former `Dockerfile` fitted no build context: it copied the legal files from the repository root and
    `target/app.jar` from the module. The `Dockerfile` and the `.dockerignore` are now copies of those of
    `torg-codex` with the labels of `dcis`, and the workflow uses `dcis-root/dcis` as build context. The image
    contains only `/app.jar`. It no longer contains `LICENSE`, `CODE_OF_CONDUCT.md`, `CONTRIBUTING.md`, and
    `SECURITY.md`; the licence stays in the label `org.opencontainers.image.licenses`.
* A local `./mvnw clean install` now installs the DCIS modules also when the build cache restores them. Before,
  `~/.m2/repository` could keep an older version of a module, and the private repository `torg-data-closed` built against
  it (see `core-root/CHANGELOG.md`).

### Chores

* `dcis-data` holds `liquibase-core` in scope `provided` and the Liquibase starter in test scope only. The tests of
  `dcis` build the schema with the test master of `dcis-data-test`
  (`dcis/src/test/resources/config/application.yaml`).
* The tests use invented account names (`tester42`, `test-player-a`) instead of a real account name.
* The workflow `dcis-container.yml` also starts for changes of `codex-domain` and `codex-root/pom.xml`, which the
  DCIS uses, of the root `pom.xml`, of `.mvn/`, of `mvnw`, and of itself. It builds without the build cache
  (ADR-036).
* Integration tests run against PostgreSQL 19 (`postgres:19-alpine`) instead of 17.
* The JaCoCo coverage gate comes from the shared parent `spring-boot-starter-parent` (ADR-039); `dcis` no longer
  declares its own.

## 1.4.0 (2026-12-15)

### Chores

* The container starts the JVM with `-Dio.netty.transport.noNative=true`: Netty (Lettuce, Reactor Netty) uses its Java
  transport and loads no native library, so Java 25 no longer warns about restricted `System::loadLibrary` calls.
* Redis session store switched off (ADR-027): `application.yaml` excludes the Spring Session and Spring Data Redis
  auto-configurations that the shared parent now brings; sessions stay in the servlet container.
* Messaging switched off: `application.yaml` also excludes the RabbitMQ and Spring Cloud Stream auto-configurations
  of the shared parent (Spring Cloud 2026.0.0); DCIS opens no broker connection.
* The source repository moved to https://github.com/Paladins-Inn/torg: the `org.opencontainers.image.source` label of
  the `dcis` image points there.
