# codex-data

This module holds the persistence of the Torg Codex: the JPA entities, the repositories, and the persistence
adapters. It holds no changelogs and no data. The schema changelogs of Liquibase live in
`torg-data/codex-data-schema`, the open data in `torg-data/codex-data-open`, the synthetic test data in
`torg-data/codex-data-test`, and the protected data in the private repository `torg-data-closed` (ADR-047).

All database objects of the Torg Codex live in the schema `codex`, including the tables `DATABASECHANGELOG` and
`DATABASECHANGELOGLOCK` of Liquibase. Every changeset carries the label `<module>-<version>`, and the last changeset of
each master tags the database with the version of its module (ADR-047).

## Running the Database Updater Locally

You can apply the changelogs directly from your Git checkouts, without building an image. The generic database
updater `quay.io/paladinsinn/db-updater` reads the changelogs from mounted directories and the database from the
file `.env` in the root of this repository. The application uses the same file (`docker-compose.yaml`).

The file `.env` needs these entries:

```properties
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/<database>
SPRING_DATASOURCE_USERNAME=<user>
SPRING_DATASOURCE_PASSWORD=<password>
```

The user needs the right to create a schema in the database. One database can hold the Torg Codex and DCIS, because
each system uses a schema of its own.

1. Go to the root of this repository:

   ```shell
   cd <path to>/torg
   ```

2. Create the schema `codex` once. Liquibase does not create a missing schema. A later release of the database
   updater creates it itself (ADR-047).

   ```shell
   psql -h localhost -U <user> -d <database> -c 'CREATE SCHEMA IF NOT EXISTS codex'
   ```

3. Run the database updater with the open master:

   ```shell
   docker run --rm --network host --env-file .env \
     -e LIQUIBASE_DEFAULT_SCHEMA=codex \
     -e SPRING_LIQUIBASE_CHANGE_LOG=classpath:db/changelog/codex-open.changelog-master.yaml \
     -v "$PWD/torg-data/codex-data-schema/src/main/resources/db:/changelogs/codex-data-schema/db:ro" \
     -v "$PWD/core-root/torg-content/src/main/resources/db:/changelogs/torg-images/db:ro" \
     -v "$PWD/torg-data/codex-data-open/src/main/resources/db:/changelogs/codex-data-open/db:ro" \
     --entrypoint java quay.io/paladinsinn/db-updater:latest \
     -Dfile.encoding=UTF-8 -Duser.timezone=UTC \
     -Dloader.path=/changelogs/codex-data-schema,/changelogs/torg-images,/changelogs/codex-data-open \
     -cp /app.jar org.springframework.boot.loader.launch.PropertiesLauncher --update-database
   ```

Each mount is one class path root of the database updater. It holds only the directory `db/`, so the changesets keep
the file names `db/changelog/...` that Liquibase records. Mount only `db/` and never the whole `src/main/resources`:
the file `application.yaml` of a module would replace the configuration of the database updater.

To use another master, change `SPRING_LIQUIBASE_CHANGE_LOG` and the mounts:

| Master | Data | Mounts |
| :--- | :--- | :--- |
| `codex-schema.changelog-master.yaml` | none | `codex-data-schema`, `torg-images` |
| `codex-open.changelog-master.yaml` | open data | `codex-data-schema`, `torg-images`, `codex-data-open` |
| `codex-test.changelog-master.yaml` | synthetic test data | `codex-data-schema`, `torg-images`, `codex-data-test` |
| `codex-closed.changelog-master.yaml` | open and protected data | `codex-data-schema`, `torg-images`, `codex-data-open`, and `codex-data-closed` of the private repository `torg-data-closed` (see its `README.md`) |

A second run with the same files changes nothing. To start again, drop the schema with
`DROP SCHEMA codex CASCADE` and repeat steps 2 and 3. Do not mix masters in one schema: the open and the test master
load different data into the same tables.
