# cen-data

This module holds the persistence of Core Earth News (CEN): the JPA entities, the repositories, and the persistence
adapters. It holds no changelogs and no data. The schema changelogs of Liquibase live in
`torg-data/cen-data-schema`, the open data in `torg-data/cen-data-open`, and the synthetic test data in
`torg-data/cen-data-test` (ADR-047). CEN has no protected data.

All database objects of CEN live in the schema `cen`, including the tables `DATABASECHANGELOG` and
`DATABASECHANGELOGLOCK` of Liquibase. Every changeset carries the label `<module>-<version>`, and the last changeset of
each master tags the database with the version of its module (ADR-047).

## Running the Database Updater Locally

You can apply the changelogs directly from your Git checkouts, without building an image. The generic database
updater `quay.io/paladinsinn/db-updater` reads the changelogs from mounted directories and the database from the
file `.env` in the root of this repository. The applications use the same file (`docker-compose.yaml`). The entries of
`.env`, the rules for the mounts, and the behaviour of a second run are described in
[`codex-root/codex-data/README.md`](../../codex-root/codex-data/README.md#running-the-database-updater-locally).
One database can hold all systems, because each system uses a schema of its own.

1. Go to the root of this repository:

   ```shell
   cd <path to>/torg
   ```

2. Run the database updater with the open master. It creates the schema `cen` if it is missing (ADR-047).

   ```shell
   docker run --rm --network host --env-file .env \
     -e LIQUIBASE_DEFAULT_SCHEMA=cen \
     -e SPRING_LIQUIBASE_CHANGE_LOG=classpath:db/changelog/cen-open.changelog-master.yaml \
     -v "$PWD/torg-data/cen-data-schema/src/main/resources/db:/changelogs/cen-data-schema/db:ro" \
     -v "$PWD/core-root/torg-content/src/main/resources/db:/changelogs/torg-images/db:ro" \
     -v "$PWD/core-root/torg-security/src/main/resources/db:/changelogs/torg-security/db:ro" \
     -v "$PWD/torg-data/cen-data-open/src/main/resources/db:/changelogs/cen-data-open/db:ro" \
     --entrypoint java quay.io/paladinsinn/db-updater:latest \
     -Dfile.encoding=UTF-8 -Duser.timezone=UTC \
     -Dloader.path=/changelogs/cen-data-schema,/changelogs/torg-images,/changelogs/torg-security,/changelogs/cen-data-open \
     -cp /app.jar org.springframework.boot.loader.launch.PropertiesLauncher --update-database
   ```

To use another master, change `SPRING_LIQUIBASE_CHANGE_LOG` and the mounts:

| Master | Data | Mounts |
| :--- | :--- | :--- |
| `cen-schema.changelog-master.yaml` | none | `cen-data-schema`, `torg-images`, `torg-security` |
| `cen-open.changelog-master.yaml` | open data | `cen-data-schema`, `torg-images`, `torg-security`, `cen-data-open` |
| `cen-test.changelog-master.yaml` | synthetic test data | `cen-data-schema`, `torg-images`, `torg-security`, `cen-data-test` |

To start again, drop the schema with `DROP SCHEMA cen CASCADE` and repeat step 2.
