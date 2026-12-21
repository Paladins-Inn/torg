# dcis-data

This module holds the persistence of the Delphi Council Information System (DCIS): the JPA entities, the
repositories, and the persistence adapters. It holds no changelogs and no data. The schema changelogs of Liquibase
live in `torg-data/dcis-data-schema`, the open data in `torg-data/dcis-data-open`, the synthetic test data in
`torg-data/dcis-data-test`, and the protected data in the private repository `torg-data-closed` (ADR-047).

All database objects of DCIS live in the schema `dcis`, including the tables `DATABASECHANGELOG` and
`DATABASECHANGELOGLOCK` of Liquibase. Every changeset carries the label `<module>-<version>`, and the last changeset of
each master tags the database with the version of its module (ADR-047).

## Running the Database Updater Locally

You can apply the changelogs directly from your Git checkouts, without building an image. The generic database
updater `quay.io/paladinsinn/db-updater` reads the changelogs from mounted directories and the database from the
file `.env` in the root of this repository. The applications use the same file (`docker-compose.yaml`). The entries of
`.env`, the rules for the mounts, and the behaviour of a second run are described in
[`codex-root/codex-data/README.md`](../../codex-root/codex-data/README.md#running-the-database-updater-locally).
One database can hold DCIS and the Torg Codex, because each system uses a schema of its own.

1. Go to the root of this repository:

   ```shell
   cd <path to>/torg
   ```

2. Create the schema `dcis` once. Liquibase does not create a missing schema. A later release of the database updater
   creates it itself (ADR-047).

   ```shell
   psql -h localhost -U <user> -d <database> -c 'CREATE SCHEMA IF NOT EXISTS dcis'
   ```

3. Run the database updater with the open master:

   ```shell
   docker run --rm --network host --env-file .env \
     -e LIQUIBASE_DEFAULT_SCHEMA=dcis \
     -e SPRING_LIQUIBASE_CHANGE_LOG=classpath:db/changelog/dcis-open.changelog-master.yaml \
     -v "$PWD/torg-data/dcis-data-schema/src/main/resources/db:/changelogs/dcis-data-schema/db:ro" \
     -v "$PWD/core-root/torg-content/src/main/resources/db:/changelogs/torg-images/db:ro" \
     -v "$PWD/torg-data/dcis-data-open/src/main/resources/db:/changelogs/dcis-data-open/db:ro" \
     --entrypoint java quay.io/paladinsinn/db-updater:latest \
     -Dfile.encoding=UTF-8 -Duser.timezone=UTC \
     -Dloader.path=/changelogs/dcis-data-schema,/changelogs/torg-images,/changelogs/dcis-data-open \
     -cp /app.jar org.springframework.boot.loader.launch.PropertiesLauncher --update-database
   ```

To use another master, change `SPRING_LIQUIBASE_CHANGE_LOG` and the mounts:

| Master | Data | Mounts |
| :--- | :--- | :--- |
| `dcis-schema.changelog-master.yaml` | none | `dcis-data-schema`, `torg-images` |
| `dcis-open.changelog-master.yaml` | open data | `dcis-data-schema`, `torg-images`, `dcis-data-open` |
| `dcis-test.changelog-master.yaml` | synthetic test data | `dcis-data-schema`, `torg-images`, `dcis-data-test` |
| `dcis-closed.changelog-master.yaml` | open and protected data | `dcis-data-schema`, `torg-images`, `dcis-data-open`, and `dcis-data-closed` of the private repository `torg-data-closed` (see its `README.md`) |

To start again, drop the schema with `DROP SCHEMA dcis CASCADE` and repeat steps 2 and 3.
