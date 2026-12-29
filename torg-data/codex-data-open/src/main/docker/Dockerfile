# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
# Data image codex-data-open (ADR-047): the open data of the Torg Codex for the database updater job and the
# application pod. It contains no program; Kubernetes mounts it as a read-only image volume at /data.
#
# Layout:
#   /data/db/...             open master changelog and open data, with the paths below db/ unchanged
#   /data/articles/          open articles (credits.md, about.md), read by torg-codex through torg.codex.articles.location
#   /data/torg-data.yaml     metadata: system, data version, compatible schema versions
#
# Build context: a staging directory with the subdirectories db/ and articles/ and the file torg-data.yaml, which
# Maven generates in torg-data/codex-data-open/target/docker (process-resources).
#
# Build arguments: VERSION (data version), SCHEMA_VERSIONS (Maven property torg.data.schema-versions).

FROM scratch

ARG VERSION=unknown
ARG SCHEMA_VERSIONS=unknown
LABEL org.opencontainers.image.title="codex-data-open" \
      org.opencontainers.image.description="Open data of the Torg Codex for the database updater and the application" \
      org.opencontainers.image.version="${VERSION}" \
      org.opencontainers.image.vendor="Paladins Inn" \
      org.opencontainers.image.source="https://github.com/Paladins-Inn/torg" \
      org.opencontainers.image.licenses="AGPL-3.0-or-later" \
      de.paladins-inn.torg.schema-versions="${SCHEMA_VERSIONS}"

COPY --chown=1000:1000 --chmod=0555 db/ /data/db/
COPY --chown=1000:1000 --chmod=0555 articles/ /data/articles/
COPY --chown=1000:1000 --chmod=0444 torg-data.yaml /data/torg-data.yaml
