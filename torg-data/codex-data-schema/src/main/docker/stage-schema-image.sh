#!/usr/bin/env bash
#
# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
#
#
# Stages the build context of the schema image codex-data-schema (ADR-047, Dockerfile next to this script):
#   target/docker/schema/db/...    schema changelogs of codex-data-schema and of the core modules torg-content
#                                  (torg-images, torg-system-information), torg-persistence, and torg-security, with the
#                                  paths below db/
#                                  unchanged
#
# Only files that git tracks (or that are new and not ignored) are copied, so the image never contains git-ignored
# files of an older working copy. The changelogs are taken from the sources; no Maven build is needed.
#
# Usage:        stage-schema-image.sh
# Build:        docker build --build-arg VERSION=<version> -f torg-data/codex-data-schema/src/main/docker/Dockerfile \
#                 torg-data/codex-data-schema/target/docker/schema

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../../.." && pwd)"
MODULE="${ROOT}/torg-data/codex-data-schema"
CONTEXT="${MODULE}/target/docker/schema"
MASTER="db/changelog/codex-schema.changelog-master.yaml"

fail() { echo "ERROR: $*" >&2; exit 1; }

[[ -f "${MODULE}/src/main/resources/${MASTER}" ]] || fail "${MASTER} is missing in codex-data-schema"

rm -rf "${CONTEXT}"
mkdir -p "${CONTEXT}/db"

# copy_changelogs <module dir>: copies the tracked files below src/main/resources/db into the context.
copy_changelogs() {
  local module="$1"
  local relative="${module#"${ROOT}/"}"
  local copied=0
  while IFS= read -r -d '' tracked; do
    local file="${tracked#"${relative}/src/main/resources/"}"
    (cd "${module}/src/main/resources" && cp --parents "${file}" "${CONTEXT}")
    copied=$((copied + 1))
  done < <(git -C "${ROOT}" ls-files -z --cached --others --exclude-standard -- "${relative}/src/main/resources/db")
  [[ "${copied}" -gt 0 ]] || fail "no changelog files in ${relative}"
}

copy_changelogs "${MODULE}"
copy_changelogs "${ROOT}/core-root/torg-content"
copy_changelogs "${ROOT}/core-root/torg-persistence"
copy_changelogs "${ROOT}/core-root/torg-security"

echo "Staged ${CONTEXT} ($(find "${CONTEXT}" -type f | wc -l) files)"
