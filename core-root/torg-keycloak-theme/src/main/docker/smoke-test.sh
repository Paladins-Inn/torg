#!/usr/bin/env bash
# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Smoke test of the theme image (ADR-063): Keycloak renders the login page, the account console, the admin
# console, and an email of a realm with the theme torganized-play. The workflow keycloak-theme-image.yml runs it before the push; it also runs on a workstation.
#
# Usage: smoke-test.sh <theme image> <Keycloak image>
#
# The script needs docker (or podman with the docker command) and a Mailpit server. Environment:
#   KC_PORT      HTTP port of the test Keycloak on the host network (default 8080)
#   SMTP_HOST    SMTP host of Mailpit, seen from the host network (default localhost)
#   SMTP_PORT    SMTP port of Mailpit (default 1025)
#   MAILPIT_URL  base URL of the Mailpit API (default http://localhost:8025)
set -euo pipefail

THEME_IMAGE="${1:?theme image missing}"
KEYCLOAK_IMAGE="${2:?Keycloak image missing}"
KC_PORT="${KC_PORT:-8080}"
SMTP_HOST="${SMTP_HOST:-localhost}"
SMTP_PORT="${SMTP_PORT:-1025}"
MAILPIT_URL="${MAILPIT_URL:-http://localhost:8025}"
KC_URL="http://localhost:${KC_PORT}"
REALM=torg-theme-smoke
CONTAINER=torg-theme-smoke

WORK="$(mktemp -d)"
cleanup() {
  docker rm -f "${CONTAINER}" > /dev/null 2>&1 || true
  chmod -R u+w "${WORK}"
  rm -rf "${WORK}"
}
trap cleanup EXIT

# The image is FROM scratch and holds no program, so the test copies its content out of a stopped container and
# mounts it like the image volume of the Keycloak pod. The image copies its directories read-only, and tar sets the
# modes of the directories only after the extraction.
container="$(docker create "${THEME_IMAGE}" /unused)"
docker cp "${container}:/theme/." - | tar -x --delay-directory-restore -C "${WORK}"
docker rm "${container}" > /dev/null
test -f "${WORK}/torganized-play/login/theme.properties"
test -f "${WORK}/torganized-play/login/resources/css/torg.css"
test -f "${WORK}/torganized-play/email/html/template.ftl"
test -f "${WORK}/torganized-play/account/theme.properties"
test -f "${WORK}/torganized-play/admin/theme.properties"

docker run -d --name "${CONTAINER}" --network host \
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin \
  -e KC_HTTP_PORT="${KC_PORT}" -e KC_HTTP_MANAGEMENT_PORT="$((KC_PORT + 1))" \
  -v "${WORK}/torganized-play:/opt/keycloak/themes/torganized-play:ro" \
  "${KEYCLOAK_IMAGE}" start-dev > /dev/null

if ! timeout 180 bash -c "until curl -sf -o /dev/null '${KC_URL}/realms/master'; do sleep 3; done"; then
  docker logs --tail 50 "${CONTAINER}"
  exit 1
fi

kcadm() { docker exec "${CONTAINER}" /opt/keycloak/bin/kcadm.sh "$@"; }
kcadm config credentials --server "${KC_URL}" --realm master --user admin --password admin
kcadm create realms -s realm="${REALM}" -s enabled=true -s displayName="Torg Theme Smoke" \
  -s loginTheme=torganized-play -s emailTheme=torganized-play \
  -s accountTheme=torganized-play -s adminTheme=torganized-play \
  -s smtpServer.host="${SMTP_HOST}" -s smtpServer.port="${SMTP_PORT}" -s smtpServer.from=smoke@example.org
kcadm create clients -r "${REALM}" -s clientId=smoke -s publicClient=true -s 'redirectUris=["http://localhost/*"]'
kcadm create users -r "${REALM}" -s username=smoke -s email=smoke@example.org -s enabled=true

# The checks of the stylesheets use no grep -q: it closes the pipe at the first match, and curl then fails.
# Login page: the theme links its stylesheet, and Keycloak serves it.
PAGE="$(curl -sf "${KC_URL}/realms/${REALM}/protocol/openid-connect/auth?client_id=smoke&response_type=code&scope=openid&redirect_uri=http%3A%2F%2Flocalhost%2Fcallback")"
CSS_PATH="$(grep -o '/resources/[^"]*/login/torganized-play/css/torg.css' <<< "${PAGE}" | head -n 1)"
test -n "${CSS_PATH}"
curl -sf "${KC_URL}${CSS_PATH}" | grep -- '--torg-accent' > /dev/null
curl -sf -o /dev/null "${KC_URL}${CSS_PATH%css/torg.css}img/torg_logo.webp"
echo "login page uses ${CSS_PATH}"

# Consoles: each page links the stylesheet, the logo, and the favicon of the theme and still finds the application of
# its base theme. The pages load without a login; only the React application signs the user in.
check_console() {
  local type="$1" url="$2" page base script
  page="$(curl -sf "${url}")"
  base="$(grep -o "/resources/[^\"]*/${type}/torganized-play/css/torg-console.css" <<< "${page}" | head -n 1)"
  test -n "${base}"
  base="${base%/css/torg-console.css}"
  curl -sf "${KC_URL}${base}/css/torg-console.css" | grep -- '--torg-accent' > /dev/null
  grep -q '"logo": "img/torg_logo.webp"' <<< "${page}"
  curl -sf -o /dev/null "${KC_URL}${base}/img/torg_logo.webp"
  grep -q "href=\"${base}/img/favicon.ico\"" <<< "${page}"
  curl -sf -o /dev/null "${KC_URL}${base}/img/favicon.ico"
  script="$(grep -o "${base}/assets/main-[^\"]*\.js" <<< "${page}" | head -n 1)"
  test -n "${script}"
  curl -sf -o /dev/null "${KC_URL}${script}"
  echo "${type} console uses ${base}"
}
check_console account "${KC_URL}/realms/${REALM}/account/"
check_console admin "${KC_URL}/admin/${REALM}/console/"

# Email: an action email goes through the HTML layout of the theme.
USER_ID="$(kcadm get users -r "${REALM}" -q username=smoke --fields id --format csv --noquotes)"
kcadm update "users/${USER_ID}/execute-actions-email" -r "${REALM}" -b '["UPDATE_PASSWORD"]'
MESSAGE_ID="$(curl -sf "${MAILPIT_URL}/api/v1/search?query=to:smoke@example.org" \
  | python3 -I -c 'import json, sys; print(json.load(sys.stdin)["messages"][0]["ID"])')"
curl -sf "${MAILPIT_URL}/api/v1/message/${MESSAGE_ID}" \
  | python3 -I -c '
import json, sys
message = json.load(sys.stdin)
assert "#efe7d4" in message["HTML"], "the HTML part lacks the Torg layout"
assert "Torg Theme Smoke" in message["HTML"], "the HTML part lacks the name of the realm"
assert message["Text"].strip(), "the text part is empty"
'
echo "email ${MESSAGE_ID} uses the Torg layout"
