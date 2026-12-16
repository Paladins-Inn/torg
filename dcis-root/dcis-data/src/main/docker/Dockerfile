# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
# Schema image of DCIS (ADR-047): a FROM scratch image that only carries files. It holds the Liquibase changelogs
# of dcis-data and torg-images (paths below db/ unchanged, so the recorded file names stay the same) and the jar with
# the custom changes of dcis-data. The database updater applies the schema before every rollout. All objects live in
# the schema dcis, so set LIQUIBASE_DEFAULT_SCHEMA=dcis for the database updater, which creates the schema first. The
# file db/changelog/dcis-data-version.properties belongs to the changelogs and is part of the copied db/ directory.
#
# Build (the file is filtered by Maven; the build context is target/image):
#   ./mvnw -pl :dcis-data -am package
#   docker build -t dcis-data-schema dcis-root/dcis-data/target/image
FROM scratch

LABEL org.opencontainers.image.title="dcis-data-schema" \
      org.opencontainers.image.description="Database schema of the Delphi Council Information System (DCIS)" \
      org.opencontainers.image.version="@project.version@" \
      org.opencontainers.image.vendor="Paladins Inn" \
      org.opencontainers.image.source="https://github.com/Paladins-Inn/torg" \
      org.opencontainers.image.licenses="AGPL-3.0-or-later"

COPY schema/db/ /schema/db/
COPY schema/lib/dcis-data-*.jar /schema/lib/dcis-data.jar
