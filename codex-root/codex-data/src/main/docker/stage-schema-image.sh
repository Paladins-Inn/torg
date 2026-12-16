#!/usr/bin/env bash
#
# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
#
#
# Stages the build context of the schema image codex-data-schema (ADR-047, Dockerfile in schema/ next to this
# script):
#   target/docker/schema/db/...                schema changelogs of codex-data and of the core module torg-images,
#                                              with the paths below db/ unchanged
#   target/docker/schema/lib/codex-data.jar    the jar of codex-data without its db/ directory (the classes with
#                                              the custom changes)
#
# Only files that git tracks (or that are new and not ignored) are copied, so the image never contains git-ignored
# files of an older working copy.
#
# Prerequisite: ./mvnw -B -pl :codex-data package   (the jar; the changelogs are taken from the sources)
# Usage:        stage-schema-image.sh
# Build:        docker build --build-arg VERSION=<version> -f codex-root/codex-data/src/main/docker/schema/Dockerfile \
#                 codex-root/codex-data/target/docker/schema

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../../.." && pwd)"
MODULE="${ROOT}/codex-root/codex-data"
CONTEXT="${MODULE}/target/docker/schema"
MASTER="db/changelog/codex-schema.changelog-master.yaml"

fail() { echo "ERROR: $*" >&2; exit 1; }

JAR="$(find "${MODULE}/target" -maxdepth 1 -name 'codex-data-*.jar' ! -name '*-sources.jar' ! -name '*-tests.jar' \
  | head -n 1)"
[[ -n "${JAR}" ]] || fail "the jar of codex-data is missing - run ./mvnw -B -pl :codex-data package"
[[ -f "${MODULE}/src/main/resources/${MASTER}" ]] || fail "${MASTER} is missing in codex-data"

rm -rf "${CONTEXT}"
mkdir -p "${CONTEXT}/db" "${CONTEXT}/lib"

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
copy_changelogs "${ROOT}/core-root/torg-images"
cp "${JAR}" "${CONTEXT}/lib/codex-data.jar"
# The changelogs live in /schema/db. A second copy inside the jar makes Liquibase fail with "Found 2 files with the
# path", because the database updater puts the directory and the jar on one class path. The jar keeps only the classes.
zip -q -d "${CONTEXT}/lib/codex-data.jar" 'db/*' || fail "cannot remove db/ from the jar (zip is required)"

echo "Staged ${CONTEXT} ($(find "${CONTEXT}" -type f | wc -l) files)"
