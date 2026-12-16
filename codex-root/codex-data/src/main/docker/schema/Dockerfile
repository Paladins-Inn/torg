# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
# Schema image codex-data-schema (ADR-047): the schema changelogs of the Torg Codex for the database updater job.
# It contains no program; Kubernetes mounts it as a read-only image volume at /schema.
#
# Layout:
#   /schema/db/...                 schema master and schema changelogs of codex-data and of the core module
#                                  torg-images, with the paths below db/ unchanged
#   /schema/lib/codex-data.jar     the Liquibase custom changes of codex-data, which the database updater adds to
#                                  its class path
#
# Build context: a staging directory with the subdirectories db/ and lib/.
#
# Build argument: VERSION (schema version, equal to the version of the application).

FROM scratch

ARG VERSION=unknown
LABEL org.opencontainers.image.title="codex-data-schema" \
      org.opencontainers.image.description="Schema changelogs of the Torg Codex for the database updater" \
      org.opencontainers.image.version="${VERSION}" \
      org.opencontainers.image.vendor="Paladins Inn" \
      org.opencontainers.image.source="https://github.com/Paladins-Inn/torg" \
      org.opencontainers.image.licenses="AGPL-3.0-or-later"

COPY --chown=1000:1000 --chmod=0555 db/ /schema/db/
COPY --chown=1000:1000 --chmod=0555 lib/ /schema/lib/
