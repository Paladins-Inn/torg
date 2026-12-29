# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
# Theme image torganized-play-keycloak-theme (ADR-063): the Keycloak theme torganized-play for the realm of the Torg
# Codex and DCIS. It contains no program; Kubernetes mounts it as a read-only image volume into the Keycloak pod.
#
# Layout:
#   /theme/torganized-play/login/   login theme, parent keycloak.v2
#   /theme/torganized-play/email/   email theme, parent keycloak
#   /theme/torganized-play/account/ account theme, parent keycloak.v3
#   /theme/torganized-play/admin/   admin theme, parent keycloak.v2
#
# The Keycloak pod mounts the subdirectory theme/torganized-play at /opt/keycloak/themes/torganized-play.
#
# Build context: core-root/torg-keycloak-theme/target/classes, which Maven fills in process-resources.
#
# Build argument: VERSION (version of the release component keycloak-theme from keycloak-theme-version.properties).

FROM scratch

ARG VERSION=unknown
LABEL org.opencontainers.image.title="torganized-play-keycloak-theme" \
      org.opencontainers.image.description="Keycloak theme torganized-play of the Torg Codex and DCIS" \
      org.opencontainers.image.version="${VERSION}" \
      org.opencontainers.image.vendor="Paladins Inn" \
      org.opencontainers.image.source="https://github.com/Paladins-Inn/torg" \
      org.opencontainers.image.licenses="AGPL-3.0-or-later AND Apache-2.0"

COPY --chown=1000:0 --chmod=0555 theme/torganized-play/ /theme/torganized-play/
