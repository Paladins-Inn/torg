# Faction as a DCIS Data Object with a Slug (Design)

Status: draft for approval, 2026-12-21.

## Intent

A faction is the tenant of the DCIS (ADR-043), but today it is only a slug in `dcis.catalog.factions`. It has no table,
no UUID, and no API to maintain it. Factions become a data object of their own. The API addresses a faction by its UUID
or by its slug on the same path, so that URLs are readable and references from outside stay stable.

## Goals

* New data object `Faction` (domain, JPA entity, table `dcis_faction`) with UUID, slug, name, description, and the audit
  fields of the other data objects. ADR-053 already lists factions among the objects with a history.
* REST resource `/api/faction` with list and create, and `/api/faction/{id}` for get, update, and delete, where the path
  variable is either a UUID or a slug.
* Maintenance by the roles `Orga` and `Admin`. Reading stays anonymous, like `GET /api/factions` today.
* The list of factions comes from the table. `CatalogReferencePort` reads it; `dcis.catalog.factions` is removed,
  `dcis.catalog.default-faction` stays.

## Non-goals and anti-goals

* Operatives and users (handler, commander, judge, orga, admin) get no slug.
* No `by-slug` path segment. No code that inspects the path variable to decide between UUID and slug.
* A slug is never changed and never reused for another faction. No transfer of operatives between factions.
* No faction catalog in the Torg Codex (the later step named in ADR-043).

## Constraints

* Hexagonal layers and module rules of the constitution; MapStruct mappers inside the adapter packages.
* Schema change as a new changeset `2026-12-21-003-expand` with author `paladins-inn` and the label of the module
  version; applied changesets stay untouched (ADR-047). The step is expand only (new table and seed).
* DCIS is unreleased (2.0.1-SNAPSHOT): no breaking markers and no compatibility shims for the removed yaml list.
* Tests: JUnit 5, AssertJ, Mockito; 100 % line, branch, and method coverage of new code; synthetic data only.

## Approaches

1. **Immutable slug, soft delete (chosen).** The slug is set at creation and never changes. `PUT` changes name and
   description only. `DELETE` sets `deleted` and answers 409 while active operatives use the faction. Stable references
   by construction; no migration of `dcis_operative.faction_slug`.
2. **Changeable slug.** More flexible, but needs a migration of all `faction_slug` values, aliases for old slugs, and a
   three-phase expand and contract (ADR-004). It contradicts "stable references". Rejected.
3. **Two controllers or a `by-slug` segment.** Rejected by the user; the same path with two typed variables is simpler
   for clients.

## Design

### Path binding

Two methods per verb on `/api/faction/{...}`, told apart by a regular expression in the path variable:

* `{id:<UUID_PATTERN>}` takes a UUID.
* `{slug:<SLUG_PATTERN>}` takes a slug.

A slug that begins with a letter is not enough: a UUID may begin with `a` to `f`, and Spring ranks two matching
patterns by specificity, not by regular expression, so both methods would match and the request fails with "Ambiguous
handler methods". `SLUG_PATTERN` therefore excludes the UUID shape with a negative lookahead. A second negative
lookahead excludes the reserved slugs:

    (?![0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$)(?!(?:new)$)[a-z][a-z0-9-]{1,62}

### Reserved Slugs

Every element with a slug is addressed by its UUID and by its slug, in the API and in the UI. The UI keeps
`GET /factions/new` (empty form) and `POST /factions/new` (create), like `/operative/new` for operatives. The slug
`new` is therefore reserved: a faction with this slug would have a detail page that the create form hides.

* `FactionSlug.RESERVED` holds the reserved slugs, today only `new`. The set can grow.
* `FactionSlug.isValid` rejects a reserved slug, and `SLUG_PATTERN` excludes it, so `/api/faction/new` and
  `/factions/new` never count as a slug path. `/api/faction/new` answers 404.
* `FactionNamingPolicy` reports a reserved slug with the violation code `violation.reserved`. `POST /api/faction`
  answers 400, and the UI form shows the localized message.
* The `CHECK` constraint of `dcis_faction` holds the same rule.
* The rule is general: every future type with a slug reserves the action paths of its UI in the same way.

One constant (`FactionSlug`, in `dcis-domain`) holds the rule. The controller mappings, the validation at creation
(400 on violation), and the database `CHECK` constraint use it. Whether `PathPatternParser` accepts the nested braces
is checked first; if not, the quantifiers are written out or a `RequestCondition` is used. The API stays the same.

### Layers

* `dcis-domain`: `Faction`, `FactionSlug` (rule and validation), a naming policy for the name length.
* `dcis-application`: ports `FactionQuery`, `FactionCommand`, `FactionPersistencePort`; `FactionService` writes the
  history entry in the transaction (ADR-053). `CatalogReferencePort` gets its factions from the persistence port.
  Roles `Orga` and `Admin` for create, update, and delete are checked at the port boundary like the operative use cases.
* `dcis-data`: `Faction` entity (equality on id only), repository, MapStruct mapper, persistence adapter.
* `dcis`: `FactionApiController`, DTOs (summary for lists, detail for single items), `GET /api/factions` stays as the
  list of slugs and names for the UI select box and reads from the same source; OpenAPI contract extended, same media
  type `application/vnd.1.3.6.1.4.1.33132.1.v1+json`.
* `dcis-data-schema`: table `dcis_faction` (id, version, created, modified, deleted, slug unique with `CHECK` of the
  rule, name, description) and the seed row `delphi-council`, name=`Delphi Council`, description=`The Delphi Council is a Core-Earth organization. It organizes the resistance against the invaders.`; `dcis-data-test` gets synthetic factions.

### Behaviour

* Unknown faction by UUID or slug: 404. A deleted faction answers 404 on get, update, and delete, and is not listed.
* Creating a slug that exists, deleted ones included: 409.
* Creating the reserved slug `new`: 400 with the violation code `violation.reserved`.
* `DELETE` of a faction with active operatives: 409.
* Faction names are translated by the catalog bundles as today; the table name is the fallback.

### Documentation

ADR-043 is changed in place (factions are data objects, path binding) with a Changelog row; ADR-053 gets a row for the
Faction history. Also: OpenAPI, user documentation of the API, the arc42 data-object page, `_include.adoc`, `_nav.adoc`,
and the CLAUDE.md indices if a page is added. The reader changelog of `torg-codex` stays untouched, because the change
does not touch `torg-codex` or `codex-data`.

## Left to the builder

Column lengths, the exact text of the history entries, the DTO field names beyond slug and name, and the order of the
work packages. The work runs on a branch in a worktree and is rebased onto `main` before the squash merge.
