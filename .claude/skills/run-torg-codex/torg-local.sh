#!/usr/bin/env bash
# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
# Local run of Torg Codex without the real Keycloak and DriveThruRPG (see SKILL.md). Subcommands:
#   build       build the application jar and the changelog bundle (open data only)
#   infra       start PostgreSQL, the OIDC stand-in (mock-oauth2-server) and the DriveThruRPG stand-in (WireMock)
#   db          prepare the database (separate step, replaceable; see SKILL.md)
#   app         start the application (background; waits until it answers)
#   up          infra + db + app
#   login reader <key> | admin <role,...>   log in and print the path of a curl cookie jar (use: curl -b <jar> ...)
#                       reader: <key> from readers.json; admin: editorial roles such as ROLE_CHIEF_EDITOR
#   status      show what runs
#   down        stop everything this script started and remove the containers
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(cd "${HERE}/../../.." && pwd)"
STATE="${TORG_LOCAL_STATE:-${TMPDIR:-/tmp}/torg-local-$(id -u)}"
CTR="${CONTAINER_ENGINE:-podman}"

PG_PORT="${PG_PORT:-15432}"
OIDC_PORT="${OIDC_PORT:-8180}"
STUB_PORT="${STUB_PORT:-8089}"
APP_PORT="${APP_PORT:-8080}"
DB_PREP="${DB_PREP:-updater}"        # updater | none
ISSUER="http://localhost:${OIDC_PORT}/realms/torg"
CLIENT="torg-codex"  # sign-in client; also the API audience in local runs
DB_UPDATE_IMAGE="${DB_UPDATE_IMAGE:-localhost/torg-codex-db-update:local}"

mkdir -p "${STATE}"
log() { echo "[torg-local] $*"; }
# Dummy key of the field encryption of torg-security (32 bytes, Base64; ADR-064). Local runs only: never use it in a
# cluster, where the chart option "encryption" provides the keys.
LOCAL_ENCRYPTION_KEY="bG9jYWwtb25seS1kdW1teS1lbmNyeXB0aW9uLWtleSE="

free_port() { ! (exec 3<>"/dev/tcp/127.0.0.1/$1") 2>/dev/null; }

build() {
  cd "${ROOT}"
  ./mvnw -o -B -q package -Dmaven.test.skip=true -Djacoco.skip=true \
    -pl :torg-codex,:codex-data-schema,:codex-data-open,:torg-content,:torg-security -am 2>&1 \
    | grep -E "ERROR|BUILD" || true
  test -f codex-root/torg-codex/target/app.jar
  codex-root/codex-data/src/main/docker/assemble-changelog-bundle.sh   # public bundle: schema, torg-security, and open data
  ${CTR} build -q --build-arg VERSION=local -f codex-root/codex-data/src/main/docker/Dockerfile \
    -t "${DB_UPDATE_IMAGE}" codex-root/codex-data/target/db-updater >/dev/null
}

infra() {
  for p in "${PG_PORT}" "${OIDC_PORT}" "${STUB_PORT}"; do free_port "$p" || { log "port $p is in use"; exit 1; }; done
  ${CTR} run -d --name torg-local-db -p "127.0.0.1:${PG_PORT}:5432" -e POSTGRES_DB=torgcodex \
    -e POSTGRES_USER=torgcodex -e POSTGRES_PASSWORD=torgcodex docker.io/library/postgres:19-alpine >/dev/null
  ${CTR} run -d --name torg-local-oidc -p "127.0.0.1:${OIDC_PORT}:8080" -e SERVER_PORT=8080 \
    ghcr.io/navikt/mock-oauth2-server:2.1.10 >/dev/null
  ${CTR} run -d --name torg-local-drivethru -p "127.0.0.1:${STUB_PORT}:8080" \
    -v "${HERE}/wiremock/mappings:/home/wiremock/mappings:ro" -v "${HERE}/wiremock/__files:/home/wiremock/__files:ro" \
    docker.io/wiremock/wiremock:3.9.1 --global-response-templating >/dev/null
  until ${CTR} exec torg-local-db pg_isready -U torgcodex -d torgcodex >/dev/null 2>&1; do sleep 1; done
  until curl -fs "http://localhost:${STUB_PORT}/__admin/mappings" >/dev/null; do sleep 1; done
  until curl -fs "${ISSUER}/.well-known/openid-configuration" >/dev/null; do sleep 1; done
  log "infra up: postgres :${PG_PORT}, oidc ${ISSUER}, drivethru stub :${STUB_PORT}"
}

db() {
  case "${DB_PREP}" in
    updater)  # same mechanism as the cluster: a generic db-updater job with the changelog bundle (ADR-047)
      ${CTR} run --rm --network host -e "SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:${PG_PORT}/torgcodex" \
        -e SPRING_DATASOURCE_USERNAME=torgcodex -e SPRING_DATASOURCE_PASSWORD=torgcodex "${DB_UPDATE_IMAGE}" 2>&1 \
        | grep -E "erfolgreich|ERROR|Exception" | cut -c1-200 || true ;;
    none) log "database preparation skipped (DB_PREP=${DB_PREP})" ;;
    app) log "DB_PREP=app is gone: the application contains no liquibase-core (ADR-047)"; exit 2 ;;
    *) log "unknown DB_PREP=${DB_PREP}"; exit 2 ;;
  esac
}

app() {
  free_port "${APP_PORT}" || { log "port ${APP_PORT} is in use"; exit 1; }
  # The application never migrates its database (ADR-047, as in the cluster).
  mkdir -p "${STATE}/run"; cd "${STATE}/run"
  SPRING_PROFILES_ACTIVE="${SPRING_PROFILES_ACTIVE:-sso}" \
  SERVER_PORT="${APP_PORT}" \
  SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:${PG_PORT}/torgcodex" \
  SPRING_DATASOURCE_USERNAME=torgcodex SPRING_DATASOURCE_PASSWORD=torgcodex \
  DRIVETHRU_BASE_URL="http://localhost:${STUB_PORT}/api/vBeta" \
  SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_SSO_PROVIDER=sso \
  SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_SSO_CLIENTID="${CLIENT}" \
  SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_SSO_CLIENTSECRET=local-client-secret \
  SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_SSO_CLIENTAUTHENTICATIONMETHOD=client_secret_post \
  SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_SSO_AUTHORIZATIONGRANTTYPE=authorization_code \
  SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_SSO_REDIRECTURI='{baseUrl}/admin/login/oauth2/code/sso' \
  SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_SSO_SCOPE=openid,profile,email \
  SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_SSO_ISSUERURI="${ISSUER}" \
  SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUERURI="${ISSUER}" \
  SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_AUDIENCES="${CLIENT}" \
  TORG_ENCRYPTION_CURRENTKEY=local \
  TORG_ENCRYPTION_KEYS_LOCAL="${LOCAL_ENCRYPTION_KEY}" \
    nohup java -jar "${ROOT}/codex-root/torg-codex/target/app.jar" > "${STATE}/app.log" 2>&1 &
  echo $! > "${STATE}/app.pid"
  for _ in $(seq 1 90); do
    kill -0 "$(cat "${STATE}/app.pid")" 2>/dev/null || { log "application exited, see ${STATE}/app.log"; exit 1; }
    curl -fs -o /dev/null "http://localhost:${APP_PORT}/actuator/health" && { log "application up: http://localhost:${APP_PORT}"; return; }
    sleep 2
  done
  log "application did not start in time"; exit 1
}

login() {
  local jar="${STATE}/jar-$1-$(echo "${2:-none}" | tr -c 'A-Za-z0-9\n' _)"
  rm -f "${jar}"
  local base="http://localhost:${APP_PORT}"
  case "$1" in
    reader)  # DriveThruRPG application key against the stand-in; the stand-in knows only the keys of readers.json
      local csrf
      csrf=$(curl -fs -c "${jar}" -b "${jar}" "${base}/login" | grep -o 'name="_csrf" value="[^"]*' | head -1 | sed 's/.*value="//')
      curl -s -o /dev/null -c "${jar}" -b "${jar}" --data-urlencode "_csrf=${csrf}" --data-urlencode "apiKey=${2:?key}" \
        "${base}/login" ;;
    admin)   # OIDC login at the stand-in: it signs whatever claims are posted (never use outside local runs)
      local roles claims auth cb
      # roles as Keycloak group paths (ADR-025): ROLE_CHIEF_EDITOR -> /torg-codex/chief-editor,
      # ROLE_EDITOR_<codex-id> -> /torg-codex/editors/<codex-id>
      roles=""
      for r in ${2//,/ }; do
        case "${r}" in
          ROLE_ADMIN) roles="${roles}\"/torg-codex/admin\"," ;;
          ROLE_CHIEF_EDITOR) roles="${roles}\"/torg-codex/chief-editor\"," ;;
          ROLE_EDITOR_*) roles="${roles}\"/torg-codex/editors/${r#ROLE_EDITOR_}\"," ;;
          *) roles="${roles}\"/torg-codex/${r}\"," ;;
        esac
      done
      roles="[${roles%,}]"
      claims="{\"typ\":\"Bearer\",\"aud\":[\"${CLIENT}\"],\"preferred_username\":\"${3:-local-admin}\",\"name\":\"Local admin\",\"groups\":${roles}}"
      auth=$(curl -s -c "${jar}" -b "${jar}" -D- -o /dev/null "${base}/admin/oauth2/authorization/sso" | tr -d '\r' | sed -n 's/^[Ll]ocation: //p')
      cb=$(curl -s -D- -o /dev/null --data-urlencode "username=${3:-local-admin}" --data-urlencode "claims=${claims}" "${auth}" | tr -d '\r' | sed -n 's/^[Ll]ocation: //p')
      curl -s -o /dev/null -c "${jar}" -b "${jar}" "${cb}" ;;
    *) log "usage: login reader <key> | admin <role,...> [user name]"; exit 2 ;;
  esac
  echo "${jar}"
}

status() {
  ${CTR} ps --filter name=torg-local --format '{{.Names}} {{.Status}}' || true
  for n in app; do
    [[ -f "${STATE}/${n}.pid" ]] && kill -0 "$(cat "${STATE}/${n}.pid")" 2>/dev/null && log "${n} running (pid $(cat "${STATE}/${n}.pid"))"
  done
}

down() {
  for n in app; do
    [[ -f "${STATE}/${n}.pid" ]] && kill "$(cat "${STATE}/${n}.pid")" 2>/dev/null || true
    rm -f "${STATE}/${n}.pid"
  done
  ${CTR} rm -f torg-local-db torg-local-oidc torg-local-drivethru >/dev/null 2>&1 || true
  rm -rf "${STATE}"
  log "stopped"
}

case "${1:-}" in
  build) build ;; infra) infra ;; db) db ;; app) app ;;
  up) infra; db; app ;;
  login) shift; login "$@" ;;
  status) status ;; down) down ;;
  *) sed -n 2,11p "${BASH_SOURCE[0]}"; exit 2 ;;
esac
