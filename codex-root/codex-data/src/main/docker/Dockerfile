# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
# Database updater of the Torg Codex: the db-updater base image (https://github.com/Paladins-Inn/db-updater)
# plus the Liquibase changelogs of codex-data-schema, codex-data-open, and torg-images. It runs once per rollout as Kubernetes job or
# init container, before the new application version starts (ADR-011, arc42 chapter 7).
#
# Build context: the assembled changelog bundle codex-root/codex-data/target/db-updater, after
#   ./mvnw -pl :codex-data-schema,:codex-data-open,:torg-content -am package
#   codex-root/codex-data/src/main/docker/assemble-changelog-bundle.sh [--closed <codex-data-closed resources>]
#   docker build -f codex-root/codex-data/src/main/docker/Dockerfile codex-root/codex-data/target/db-updater
#
# Configuration at runtime (environment, see db-updater): SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME,
# SPRING_DATASOURCE_PASSWORD, LIQUIBASE_DEFAULT_SCHEMA, LIQUIBASE_CONTEXTS, LIQUIBASE_LABELS.

ARG DB_UPDATER_IMAGE=quay.io/paladinsinn/db-updater:latest
FROM ${DB_UPDATER_IMAGE}

ARG VERSION=unknown
ARG DB_UPDATER_IMAGE
LABEL org.opencontainers.image.title="torg-codex-db-update" \
      org.opencontainers.image.description="Liquibase changelogs of the Torg Codex database, applied by db-updater" \
      org.opencontainers.image.version="${VERSION}" \
      org.opencontainers.image.vendor="Paladins Inn" \
      org.opencontainers.image.source="https://github.com/Paladins-Inn/torg" \
      org.opencontainers.image.licenses="AGPL-3.0-or-later" \
      org.opencontainers.image.base.name="${DB_UPDATER_IMAGE}"

# The bundle is the classpath root /app/data: the changesets keep their file names (db/changelog/..., db/load/...).
COPY --chown=1000:1000 --chmod=0555 . /app/data/

# All database objects of the Torg Codex, the tables of Liquibase included, live in the schema codex (ADR-047).
ENV SPRING_LIQUIBASE_CHANGE_LOG=classpath:changelog.yaml \
    LIQUIBASE_DEFAULT_SCHEMA=codex

USER 1000
# Same JVM settings as the base image; the PropertiesLauncher of the Spring Boot jar adds /app/data to the
# classpath (loader.path), which the JarLauncher of "java -jar" does not support.
ENTRYPOINT ["java", "-XX:+ExitOnOutOfMemoryError", "-XX:MaxRAMPercentage=75.0", "-Dfile.encoding=UTF-8", "-Duser.timezone=UTC", "-Dloader.path=/app/data", "-cp", "/app.jar", "org.springframework.boot.loader.launch.PropertiesLauncher", "--update-database"]
