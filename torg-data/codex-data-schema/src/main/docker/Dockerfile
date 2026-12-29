# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
# Schema image codex-data-schema (ADR-047): the schema changelogs of the Torg Codex for the database updater job.
# It contains no program; Kubernetes mounts it as a read-only image volume at /schema.
#
# Layout:
#   /schema/db/...                 schema master and schema changelogs of codex-data-schema and of the core modules
#                                  torg-content (torg-images, torg-system-information), torg-persistence, and
#                                  torg-security, with the
#                                  paths below db/ unchanged
#
# The image holds no jar: the schema has no Liquibase custom changes (ADR-047), and a jar with db/ inside would make
# the database updater find every changelog twice ("Found 2 files with the path").
#
# Build context: a staging directory with the subdirectory db/ (stage-schema-image.sh next to this file).
#
# Build argument: VERSION (schema version, the version of codex-data-schema).

FROM scratch

ARG VERSION=unknown
LABEL org.opencontainers.image.title="codex-data-schema" \
      org.opencontainers.image.description="Schema changelogs of the Torg Codex for the database updater" \
      org.opencontainers.image.version="${VERSION}" \
      org.opencontainers.image.vendor="Paladins Inn" \
      org.opencontainers.image.source="https://github.com/Paladins-Inn/torg" \
      org.opencontainers.image.licenses="AGPL-3.0-or-later"

COPY --chown=1000:1000 --chmod=0555 db/ /schema/db/
