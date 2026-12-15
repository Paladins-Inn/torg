#!/usr/bin/env bash
#
# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Builds the FULL database updater image locally: the public changelogs plus the git-ignored proprietary
# catalog loads (ADR-037) of this working copy. The CI workflow torg-codex-db-update.yml builds the public
# variant only.
#
# The full image contains licensed catalog content. It is pushed only from here, to the PRIVATE repository
# quay.io/klenkes74/torg-codex-db-update; the public variant goes to quay.io/paladinsinn/torg-codex-db-update.
#
# Usage: build-full-image.sh [--skip-build] [--push]
#   --skip-build  reuse target/classes of codex-data and torg-images instead of running Maven
#   --push        push the image after building (asks for confirmation)
# Environment: IMAGE (default quay.io/klenkes74/torg-codex-db-update), CONTAINER_TOOL (podman or docker),
#              DB_UPDATER_IMAGE (default quay.io/paladinsinn/db-updater:latest),
#              PULL_BASE (default true: pull the base image before building; false for a local base image)

set -euo pipefail

SKIP_BUILD=false
PUSH=false
for argument in "$@"; do
  case "${argument}" in
    --skip-build) SKIP_BUILD=true ;;
    --push) PUSH=true ;;
    *) echo "usage: $0 [--skip-build] [--push]" >&2; exit 2 ;;
  esac
done

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../../.." && pwd)"
DOCKER_DIR="${ROOT}/codex-root/codex-data/src/main/docker"
IMAGE="${IMAGE:-quay.io/klenkes74/torg-codex-db-update}"
DB_UPDATER_IMAGE="${DB_UPDATER_IMAGE:-quay.io/paladinsinn/db-updater:latest}"
PULL_BASE="${PULL_BASE:-true}"
CONTAINER_TOOL="${CONTAINER_TOOL:-$(command -v podman > /dev/null && echo podman || echo docker)}"

cd "${ROOT}"
[[ -f codex-root/codex-data/src/main/resources/db/load/torg-data-load.yaml ]] \
  || { echo "ERROR: proprietary data load missing in this working copy" >&2; exit 1; }

if [[ "${SKIP_BUILD}" == false ]]; then
  ./mvnw --batch-mode --no-transfer-progress -pl :codex-data,:torg-images -am package
fi

VERSION="$(./mvnw -B -q help:evaluate -f codex-root/torg-codex/pom.xml -Dexpression=project.version -DforceStdout)"
TAG="${IMAGE}:${VERSION}"

PULL_OPTION=()
if [[ "${PULL_BASE}" == true ]]; then
  PULL_OPTION=(--pull)
fi

"${DOCKER_DIR}/assemble-changelog-bundle.sh" --with-proprietary
"${CONTAINER_TOOL}" build "${PULL_OPTION[@]}" \
  --build-arg "VERSION=${VERSION}" --build-arg "DB_UPDATER_IMAGE=${DB_UPDATER_IMAGE}" \
  -f "${DOCKER_DIR}/Dockerfile" -t "${TAG}" codex-root/codex-data/target/db-updater
echo "Built ${TAG}"

if [[ "${PUSH}" == true ]]; then
  echo "${TAG} contains licensed catalog content. Push it only to a PRIVATE repository."
  read -r -p "Push ${TAG}? [y/N] " answer
  if [[ "${answer}" == [yY] ]]; then
    "${CONTAINER_TOOL}" push "${TAG}"
  fi
fi
