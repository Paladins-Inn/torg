#!/usr/bin/env bash
#
# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Builds and pushes the torg-codex images of a release from this working copy:
#
#   quay.io/klenkes74/torg-codex-ng:<version>          the application (Dockerfile next to this script)
#   quay.io/klenkes74/torg-codex-db-update:<version>   the FULL database updater, built by tools/build-full-image.sh
#                                                      of the private repository torg-data-closed
#
# <version> is the version of codex-root/torg-codex/pom.xml.
#
# Both images contain licensed content: the application jar bundles the gated publication assets of this working
# copy (gated/, ADR-031), and the database updater bundles the closed data of the private repository torg-data-closed
# (codex-data-closed, ADR-047; see its tools/build-full-image.sh). Both repositories are PRIVATE and fixed here, not taken from
# the environment.
# The public application image quay.io/paladinsinn/torg-codex is built by the GitHub workflow torg-codex-container.yml
# from a checkout without the git-ignored files.
#
# Both images are built before the first push, so a failed build never leaves only one of them in the registry.
# The script does not log in: without `podman login quay.io` the push fails.
#
# Usage: build-and-push-images.sh
# Environment: CLOSED_REPO (checkout of the private repository torg-data-closed; default: ../torg-data-closed next
#              to this repository)

set -euo pipefail

[[ $# -eq 0 ]] || { echo "usage: $0" >&2; exit 2; }

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
CLOSED_REPO="${CLOSED_REPO:-${ROOT}/../torg-data-closed}"
APP_IMAGE="quay.io/klenkes74/torg-codex-ng"
DB_UPDATE_IMAGE="quay.io/klenkes74/torg-codex-db-update"

cd "${ROOT}"

./mvnw --batch-mode --no-transfer-progress -pl :torg-codex,:codex-data-open -am install -DskipTests

VERSION="$(./mvnw -B -q help:evaluate -f codex-root/torg-codex/pom.xml -Dexpression=project.version -DforceStdout)"

podman build -f codex-root/torg-codex/Dockerfile -t "${APP_IMAGE}:${VERSION}" codex-root/torg-codex

# --skip-build: the Maven run above has already built codex-data, codex-data-open, and torg-images. The script takes the version from
# the same pom.xml, so both images get the same tag.
IMAGE="${DB_UPDATE_IMAGE}" CONTAINER_TOOL=podman PUBLIC_REPO="${ROOT}" \
  "${CLOSED_REPO}/tools/build-full-image.sh" --skip-build

podman push "${APP_IMAGE}:${VERSION}"
podman push "${DB_UPDATE_IMAGE}:${VERSION}"

echo "Pushed ${APP_IMAGE}:${VERSION} and ${DB_UPDATE_IMAGE}:${VERSION}"
