---
name: run-torg-codex
description: Start, run, log in to, or screenshot the Torg Codex application (codex-root/torg-codex, Spring Boot) locally without the real Keycloak or DriveThruRPG, for example to check a UI change in the real app or to test as anonymous reader, owner of a product, or chief editor. Use before falling back to `./mvnw spring-boot:test-run`, which needs Keycloak and a telemetry stack.
---

# Run Torg Codex locally

Starts PostgreSQL, a mock OIDC provider, a WireMock DriveThruRPG stand-in, and the application jar. Open data only; nothing
protected is read or copied. No production code is changed and no security check is bypassed: the application runs its
normal security chains against local stand-ins for the external identity systems.

Needs `podman` (or `CONTAINER_ENGINE=docker`), `curl`, Java 25. Ports: PostgreSQL 15432, OIDC 8180,
DriveThruRPG stand-in (WireMock) 8089, application 8080 (override with `PG_PORT`, `OIDC_PORT`, `STUB_PORT`, `APP_PORT`).

## Steps

1. Check that no other session builds: `pgrep -af plexus-classworlds`, then `/proc/<pid>/cwd` (IDE Air or IDEA
   processes are not builds).
2. Build once (offline, no tests, only the needed modules; also assembles the schema and open-data changelog bundle and the
   local updater image `localhost/torg-codex-db-update:local`):
   `.claude/skills/run-torg-codex/torg-local.sh build`
3. Start everything: `.claude/skills/run-torg-codex/torg-local.sh up` (about one minute). Or step by step: `infra`,
   `db`, `app`. State and logs live in `${TMPDIR:-/tmp}/torg-local-<uid>/` (override with `TORG_LOCAL_STATE`;
   `app.log` is ECS JSON).
4. Use `http://localhost:8080`. Log in with `torg-local.sh login ...`; it prints a curl cookie jar:
   - anonymous (free tier): no login.
   - reader without products: `login reader local-player`.
   - reader who owns products: `login reader local-owner` (core rulebook, Aysle, Drama Deck), or
     `local-core-only`. Then `curl -b <jar> http://localhost:8080/spells`.
   - chief editor (admin UI `/admin`): `login admin ROLE_CHIEF_EDITOR`.
   - invalid key: `Authorization: ApiKey nope` gives 401.
   For a browser (Playwright, screenshots) enter the key in the form at `/login`, or open `/admin` and, on the
   mock-server form, enter a user name and the claims JSON shown below (the browser form was not tried; the
   `login admin` command posts the same fields).
5. Stop and clean up when done: `.claude/skills/run-torg-codex/torg-local.sh down` (kills the application, removes the containers and the state directory). Remove the image with
   `podman rmi localhost/torg-codex-db-update:local`.

## How the roles work

- **Readers** (RBAC `ROLE_<codex-id>`, ADR-007, ADR-019): the application never sees a role from an IdP. It
  logs the reader in with a DriveThruRPG application key, loads the owned products, and maps them to
  `ROLE_<codex-id>` through `torg_publication_product_ids`. `docker.io/wiremock/wiremock:3.9.1` plays DriveThruRPG
  (`--drivethru.base-url` / `DRIVETHRU_BASE_URL`) with the declarative mappings in `wiremock/mappings` and
  `wiremock/__files` (ADR-012). Each reader is one token mapping (`applicationKey` equals the reader name, answers
  `local-token-<name>`), one library mapping (matches that `Authorization` token, serves `__files/library-<name>.json`),
  and that file with the owned `productId`s. Unknown keys and tokens get 401 from the low-priority fallbacks. To add a
  reader, copy the three files of `local-core-only` and change the name and the ids. Product ids come from
  `codex-data-open/src/main/resources/db/load/open/torg_publication_product_ids.csv` (open data): `216248` core-rulebook,
  `284210` sourcebook-aysle, `287803` deck-core. Mappings are read at container start.
- **Editors/admins** (profile `editorial`, ADR-025): Keycloak OIDC. The stand-in is `ghcr.io/navikt/mock-oauth2-server`
  with issuer `http://localhost:8180/torg`; the application is configured with `EDITORIAL_ISSUER`,
  `EDITORIAL_BROWSER_CLIENT_ID=torg-codex-admin`, `EDITORIAL_API_AUDIENCE=torg-codex-api` and two dummy client secrets.
  The mock server signs the claims entered at login. The application trusts only
  `resource_access.torg-codex-api.roles`, an access token with `typ=Bearer`, and audience `torg-codex-api`; the ID
  token needs audience `torg-codex-admin`, so the claims carry both:
  `{"typ":"Bearer","aud":["torg-codex-admin","torg-codex-api"],"resource_access":{"torg-codex-api":{"roles":["ROLE_CHIEF_EDITOR"]}}}`.
- **Limits of the admin stand-in:** `ROLE_CHIEF_EDITOR` works fully. `ROLE_EDITOR_<codex-id>` signs in but every
  catalog page answers 403, because the per-publication grants need Keycloak Authorization Services (UMA); the startup
  warning "Editorial publication resource registration failed" is the same limit and is harmless. A login without any
  role is rejected with 401, as in production. Use a real Keycloak (see `editorial-keycloak-setup.adoc`) to test
  editors.

## Database preparation (separate step)

`torg-local.sh db` is independent of the application; select it with `DB_PREP`:

- `updater` (default): the generic `db-updater` with the changelog bundle of `codex-data-schema` (schema master
  `codex-schema.changelog-master.yaml`), `torg-images`, and `codex-data-open` (open data), run with the open master
  `codex-open.changelog-master.yaml`. `assemble-changelog-bundle.sh` builds it from the working copy (only
  git-tracked or new files). This is the cluster mechanism of ADR-047 (a `PreSync` job); the application never
  migrates its database, because it contains no `liquibase-core`.
- `none`: reuse an existing database.

The open data holds every catalog entry that the free tier shows; entries of other products are present only with
their teaser fields (id, name, slug, products). Owners of other products therefore see teasers, not content.

When the images of ADR-047 exist, only the `db` step changes: run `quay.io/paladinsinn/db-updater` with the schema
image `quay.io/paladinsinn/codex-data-schema` mounted at `/schema` and `quay.io/paladinsinn/codex-data-open` at
`/data` (see `testing.adoc`, "Database Updater Job"), or the build of the modules in the working copy. `build`,
`infra`, `app`, and `login` stay as they are.
Never use the local image `quay.io/klenkes74/torg-codex-db-update` (full, protected data).

## Not started

- Redis session store and RabbitMQ cluster events are off by default (profiles `redis` and `messaging` are not
  active). Discord is off (profile `discord` not active). Telemetry export is off.
- Do not use profile `dev` with the jar: it switches JTE to development mode, which needs the template sources.

## Quick checks

```
curl -s -o /dev/null -w '%{http_code}\n' localhost:8080/actuator/health        # 200
curl -s -o /dev/null -w '%{http_code} %{redirect_url}\n' localhost:8080/admin   # 302 -> /admin/oauth2/authorization/editorial
curl -s localhost:8080/ | wc -c; curl -s -b "$(torg-local.sh login reader local-owner)" localhost:8080/ | wc -c  # sizes differ
```
