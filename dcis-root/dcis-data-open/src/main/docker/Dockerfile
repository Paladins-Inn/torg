# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
# Data image of the open DCIS data (ADR-047): a FROM scratch image that only carries files. The database updater
# mounts or copies /data and applies db/changelog/dcis-open.changelog-master.yaml on top of the schema image
# dcis-data-schema.
#
# Build (the file is filtered by Maven; the build context is target/image):
#   ./mvnw -pl :dcis-data-open -am package
#   docker build -t dcis-data-open dcis-root/dcis-data-open/target/image
FROM scratch

LABEL org.opencontainers.image.title="dcis-data-open" \
      org.opencontainers.image.description="Open data of the Delphi Council Information System (DCIS)" \
      org.opencontainers.image.version="@project.version@" \
      org.opencontainers.image.vendor="Paladins Inn" \
      org.opencontainers.image.source="https://github.com/Paladins-Inn/torg" \
      org.opencontainers.image.licenses="AGPL-3.0-or-later" \
      de.paladins-inn.torg.schema-versions="@torg.data.schema-versions@"

COPY data/ /data/
COPY torg-data.yaml /data/torg-data.yaml
