#!/usr/bin/env bash
# verify-bluesky-boot helper. Usage: verify.sh build|launch [app args...]|doctor|drive <feature>|get <host> <path> [curl args...]|stop|clean
# Env: VERIFY_WORK (instance dir), VERIFY_EVIDENCE (proof root, survives clean).
set -euo pipefail

SKILL_DIR="$(cd "$(dirname "$0")" && pwd)"
REPO_BUILD="$(cd "$SKILL_DIR/../../../bluesky-boot-build" && pwd)"
WORK="${VERIFY_WORK:-$HOME/.bluesky-qa/verify-bluesky-boot/work}"
EVIDENCE_ROOT="${VERIFY_EVIDENCE:-$HOME/.bluesky-qa/verify-bluesky-boot/evidence}"
M2_TAIL="$HOME/.m2/repository"
# snapshotNormalization copies a timestamped SNAPSHOT over <artifact>-SNAPSHOT.jar inside ~/.m2 itself. That changes
# what other repos use, and fails when a running JVM holds the jar.
MVN_REPO=(-Dmaven.repo.local="$WORK/m2" -Dmaven.repo.local.tail="$M2_TAIL" -Daether.artifactResolver.snapshotNormalization=false)

die() { echo "FAIL: $*" >&2; exit 1; }
port() { [[ -f "$WORK/port" ]] || die "no port file; run launch first"; echo "$(<"$WORK/port")"; }
evidence_dir() {
  [[ -f "$WORK/run-id" ]] || die "no run-id; run launch first"
  local dir="$EVIDENCE_ROOT/$(<"$WORK/run-id")"
  [[ -d "$dir" ]] || mkdir -p "$dir"; echo "$dir"
}
file_name() { echo "${1//[^A-Za-z0-9._-]/_}"; }
# get <host> <path> [curl args...] -> prints "status<TAB>content-type" and saves body+headers to evidence
get() {
  local host="$1" path="$2"; shift 2
  local dir; dir="$(evidence_dir)"
  local name; name="$(file_name "$host$path")"
  local out
  out="$(curl -s -o "$dir/$name.body" -D "$dir/$name.headers" -w '%{http_code}\t%{content_type}' \
    -H "Host: $host" "$@" "http://127.0.0.1:$(port)$path")"
  { echo "> http://$host$path $*"; cat "$dir/$name.headers"; cat "$dir/$name.body"; echo; echo; } >> "$dir/transcript.txt"
  echo "$out"
}
headers() { cat "$(evidence_dir)/$(file_name "$1$2").headers"; }
body() { echo "$(<"$(evidence_dir)/$(file_name "$1$2").body")"; }
expect() { # expect <label> <actual> <pattern>
  # full bodies live in the evidence dir; console shows the first 160 chars
  if [[ "$2" =~ $3 ]]; then echo "PASS $1: ${2:0:160}" | tee -a "$(evidence_dir)/result.txt"
  else echo "FAIL $1: got '${2:0:160}', want /$3/" | tee -a "$(evidence_dir)/result.txt"; FAILED=1; fi
}

OLD_DOMAIN='bluesky-boot.web.domain.modules.alpha.dev-domains=http://old.verify.test/'

cmd_build() {
  mkdir -p "$WORK"
  echo "== install bluesky-boot working tree into $WORK/m2 (never ~/.m2)"
  (cd "$REPO_BUILD" && mvn -o -q "${MVN_REPO[@]}" install -pl :bluesky-boot-autoconfigure,:bluesky-boot-parent -am -DskipTests -Dspotless.check.skip=true) \
    || die "bluesky-boot install failed (offline). Retry without -o only if a dependency is missing."
  rm -rf "$WORK/app"; cp -r "$SKILL_DIR/app" "$WORK/app"
  echo "== package consumer app"
  (cd "$WORK/app" && mvn -o -q "${MVN_REPO[@]}" package -DskipTests) || die "app package failed"
  ls -l "$WORK/app/target/verify-bluesky-boot-app-0.0.1-SNAPSHOT.jar"
}

cmd_launch() {
  local jar="$WORK/app/target/verify-bluesky-boot-app-0.0.1-SNAPSHOT.jar"
  [[ -f "$jar" ]] || die "no jar; run build first"
  [[ -f "$WORK/pid" ]] && kill -0 "$(cat "$WORK/pid")" 2>/dev/null && die "instance already running (pid $(cat "$WORK/pid")); stop it first"
  echo "$(date +%Y%m%d-%H%M%S)-$$" > "$WORK/run-id"; rm -f "$WORK/port"
  cd "$WORK" # spring.config.import reads runtime.properties from here
  echo "$OLD_DOMAIN" > runtime.properties
  # A French JVM: a ko_KR or en_US answer then comes from the config, never from the machine's own locale.
  java -Duser.language=fr -Duser.country=FR -jar "$jar" "$@" > "$WORK/app.log" 2>&1 &
  echo $! > "$WORK/pid"
  for _ in $(seq 1 60); do
    if grep -q "Started VerifyApplication" "$WORK/app.log"; then
      grep -o "Tomcat started on port [0-9]*" "$WORK/app.log" | grep -o "[0-9]*$" | head -1 > "$WORK/port"
      echo "READY pid=$(cat "$WORK/pid") port=$(port) run-id=$(cat "$WORK/run-id")"; return
    fi
    kill -0 "$(cat "$WORK/pid")" 2>/dev/null || { tail -30 "$WORK/app.log"; die "app exited during startup"; }
    sleep 1
  done
  tail -30 "$WORK/app.log"; die "not ready after 60s"
}

cmd_doctor() {
  local ok=1
  [[ -f "$WORK/pid" ]] && kill -0 "$(cat "$WORK/pid")" 2>/dev/null && echo "ok   process pid=$(cat "$WORK/pid")" || { echo "bad  process not running"; ok=0; }
  local p; p="$(cat "$WORK/port" 2>/dev/null || true)"
  [[ -n "$p" ]] && echo "ok   port=$p" || { echo "bad  no port"; ok=0; }
  local s; s="$(curl -s -o /dev/null -w '%{http_code}' -H 'Host: alpha.verify.test' "http://127.0.0.1:$p/verify/context" || true)"
  [[ "$s" == 200 ]] && echo "ok   /verify/context answers 200 (our app on our port)" || { echo "bad  /verify/context -> $s"; ok=0; }
  # The jar must carry the bluesky-boot built from this working tree, not a stale snapshot.
  local built="$REPO_BUILD/bluesky-boot/target/bluesky-boot-4.2.0-SNAPSHOT.jar"
  local packed; packed="$(unzip -p "$WORK/app/target/verify-bluesky-boot-app-0.0.1-SNAPSHOT.jar" BOOT-INF/lib/bluesky-boot-4.2.0-SNAPSHOT.jar | sha256sum | cut -c1-16)"
  [[ "$packed" == "$(sha256sum "$built" | cut -c1-16)" ]] && echo "ok   app jar carries working-tree bluesky-boot ($packed)" || { echo "bad  app jar bluesky-boot differs from $built; rerun build"; ok=0; }
  [[ $ok == 1 ]] || exit 1
}

drive_module_domain() {
  expect "alpha host status" "$(get alpha.verify.test /verify/context)" '^200'
  expect "alpha host module" "$(body alpha.verify.test /verify/context)" '"moduleName":"alpha"'
  expect "beta host status" "$(get beta.verify.test /verify/context)" '^200'
  expect "beta host module" "$(body beta.verify.test /verify/context)" '"moduleName":"beta"'
  expect_module "mobile-web" m.alpha '"alpha"'
  expect_module "unknown host" other null
  expect_module "path: /verify beats /" path '"shop"'
  expect_module "path: /ver is not a prefix of /verify" edge '"main"'
  get path.verify.test /verify/send-error >/dev/null
  expect "error dispatch keeps the module" "$(body path.verify.test /verify/send-error)" '"moduleName":"shop"'
}
expect_module() { # expect_module <label> <host prefix> <json value>
  get "$2.verify.test" /verify/context >/dev/null
  expect "$1" "$(body "$2.verify.test" /verify/context)" "\"moduleName\":$3"
}
drive_locale() {
  get alpha.verify.test /verify/context -H 'Accept-Language: en-US' >/dev/null
  expect "alpha locale" "$(body alpha.verify.test /verify/context)" '"locale":"ko_KR"'
  get beta.verify.test /verify/context -H 'Accept-Language: ko-KR' >/dev/null
  expect "beta locale" "$(body beta.verify.test /verify/context)" '"locale":"en_US"'
  expect_gamma "gamma default" ko_KR
  expect_gamma "gamma disabled header" ko_KR -H 'Accept-Language: fr-FR'
  expect_gamma "gamma header" en_US -H 'Accept-Language: en-US'
  expect_gamma "gamma cookie beats header" en_US -H 'Accept-Language: ko-KR' -b LOCALE=en-US
  expect_gamma "gamma disabled cookie" ko_KR -b LOCALE=fr-FR
  expect_gamma "gamma header matches by language" en_US -H 'Accept-Language: en-GB'
  expect_gamma "gamma cookie must match exactly" ko_KR -b LOCALE=en
  expect_gamma "gamma header: highest q" en_US -H 'Accept-Language: fr-FR;q=0.5,en-US'
  expect_gamma "gamma header: second choice is not tried" ko_KR -H 'Accept-Language: fr-FR,en-US;q=0.8'
}
expect_gamma() { # expect_gamma <label> <locale> [curl args...]
  local label="$1" locale="$2"; shift 2
  get gamma.verify.test /verify/context "$@" >/dev/null
  expect "$label" "$(body gamma.verify.test /verify/context)" "\"locale\":\"$locale\""
}
drive_devcheck() {
  local path=/_check/blueskyBoot/core/blueskyModulePropertiesMap
  expect "devcheck status" "$(get alpha.verify.test $path)" '^200'
  expect "devcheck alpha domain" "$(body alpha.verify.test $path | grep -o '"webUrls":\["http://alpha[^]]*\]')" 'alpha\.verify\.test'
  expect "devcheck beta locale" "$(body alpha.verify.test $path | grep -o '"enabledLocales":\["en-US"\]')" 'en-US'
  expect "devcheck bare path" "$(get alpha.verify.test ${path#/_check})" '^404'
  local prop='/_check/blueskyBoot/core/property?key='
  get alpha.verify.test "${prop}spring.application.name" >/dev/null
  expect "devcheck property" "$(body alpha.verify.test "${prop}spring.application.name")" '^verify-bluesky-boot$'
  get alpha.verify.test "${prop}verify.api-token" >/dev/null
  expect "devcheck property masks a secret key" "$(body alpha.verify.test "${prop}verify.api-token")" '^\*{6}$'
  local messages='/_check/blueskyBoot/messageSource/messageSources?searchKeyword=verify_error'
  expect "devcheck messages status" "$(get alpha.verify.test "$messages")" '^200'
  expect "devcheck messages" "$(body alpha.verify.test "$messages")" '^\{"BlueskyException.beta.VERIFY_ERROR":"Beta error text"\}$'
  local only_ko='/_check/blueskyBoot/messageSource/messageSources?searchKeyword=only.ko'
  local english='/_check/blueskyBoot/messageSource/messageSourcesByLocale?locale=en-US&searchKeyword=verify'
  get alpha.verify.test "$only_ko" >/dev/null
  expect "devcheck messages follow the module locale" "$(body alpha.verify.test "$only_ko")" '^\{"verify.only.ko":"ko"\}$'
  get alpha.verify.test "$english" >/dev/null
  expect "devcheck messages of another locale" "$(body alpha.verify.test "$english")" '^\{"BlueskyException.beta.VERIFY_ERROR":"Beta error text"\}$'
}
drive_devcheck_off() { # needs: launch --bluesky-boot.dev-check.enabled=false
  expect "off: prefixed path" "$(get alpha.verify.test /_check/blueskyBoot/core/activeProfiles)" '^404'
  expect "off: bare path" "$(get alpha.verify.test /blueskyBoot/core/activeProfiles)" '^404'
  expect "off: messages" "$(get alpha.verify.test /_check/blueskyBoot/messageSource/messageSources)" '^404'
}
drive_problem_detail() {
  expect "error status+type" "$(get alpha.verify.test /verify/error -H 'Accept: application/json')" '^409.application/problem\+json'
  expect "error body" "$(body alpha.verify.test /verify/error)" '"status":409.*"errorCode":"VERIFY_ERROR".*"message":null'
  get beta.verify.test /verify/error -H 'Accept: application/json' >/dev/null
  expect "beta error message" "$(body beta.verify.test /verify/error)" '"message":"Beta error text"'
  expect "error page status+type" "$(get alpha.verify.test /verify/error -H 'Accept: text/html')" '^409.text/html'
  expect "error page body" "$(body alpha.verify.test /verify/error)" 'verify 409 page'
  local ie8='Mozilla/4.0 (compatible; MSIE 8.0; Windows NT 6.1)'
  expect "old browser" "$(get alpha.verify.test /verify/context -A "$ie8" -H 'Accept: application/json')" '^400.application/problem\+json'
  expect "old browser code" "$(body alpha.verify.test /verify/context)" '"errorCode":"NOT_SUPPORTED_BROWSER"'
  expect "old browser, excluded path" "$(get alpha.verify.test /css/verify.css -A "$ie8")" '^200'
}
drive_static_cache() {
  local etag
  expect "css status" "$(get alpha.verify.test /css/verify.css)" '^200'
  expect "css cache-control" "$(headers alpha.verify.test /css/verify.css | grep -i '^cache-control')" 'no-cache'
  etag="$(headers alpha.verify.test /css/verify.css | sed -n 's/^etag: *//Ip' | tr -d '\r')"
  expect "css weak etag" "$etag" '^W/'
  expect "same etag" "$(get alpha.verify.test /css/verify.css -H "If-None-Match: $etag")" '^304'
  expect "old etag" "$(get alpha.verify.test /css/verify.css -H 'If-None-Match: W/"old"')" '^200'
  expect "date alone is ignored" "$(get alpha.verify.test /css/verify.css -H 'If-Modified-Since: Fri, 01 Jan 2100 00:00:00 GMT')" '^200'
  get alpha.verify.test /webjars/none.js >/dev/null # no webjar here, but the filter answers for the path
  expect "webjars are covered" "$(headers alpha.verify.test /webjars/none.js | grep -i '^cache-control')" 'no-cache'
}
drive_static_cache_off() { # needs: launch --bluesky-boot.web.static-resource-cache.enabled=false
  expect "off: css status" "$(get alpha.verify.test /css/verify.css)" '^200'
  expect "off: no etag" "$(headers alpha.verify.test /css/verify.css | grep -ciE '^(etag|cache-control)' || true)" '^0$'
}
drive_refresh() {
  local key=bluesky-boot.web.domain.modules.alpha.dev-domains
  echo "$OLD_DOMAIN" > "$WORK/runtime.properties"; get alpha.verify.test /actuator/blueskyRefresh -X POST >/dev/null
  expect_module "before: old domain" old '"alpha"'
  echo "$key=http://new.verify.test/" > "$WORK/runtime.properties"
  expect_module "edited, not refreshed" new null
  expect "refresh status" "$(get alpha.verify.test /actuator/blueskyRefresh -X POST)" '^200'
  expect "refresh returns the changed key" "$(body alpha.verify.test /actuator/blueskyRefresh)" "^\[\"$key\"\]$"
  expect_module "after: new domain" new '"alpha"'
  expect_module "after: old domain" old null
  # not an empty file: see Gotchas in features/refresh.md
  echo verify.other=1 > "$WORK/runtime.properties"; get alpha.verify.test /actuator/blueskyRefresh -X POST >/dev/null
  expect_module "key removed: new domain" new null
  expect_module "key removed: alpha itself" alpha '"alpha"'
  echo "$OLD_DOMAIN" > "$WORK/runtime.properties"; get alpha.verify.test /actuator/blueskyRefresh -X POST >/dev/null
}
drive_refresh_off() { # needs: launch --bluesky-boot.cloud.refresh.enabled=false
  expect "off: refresh" "$(get alpha.verify.test /actuator/blueskyRefresh -X POST)" '^404'
}

cmd_drive() {
  local f="${1:-}"; FAILED=0
  declare -F "drive_${f//-/_}" >/dev/null || die "unknown feature '$f' (module-domain|locale|devcheck|devcheck-off|problem-detail|static-cache|static-cache-off|refresh|refresh-off)"
  echo "== drive $f" >> "$(evidence_dir)/result.txt"
  "drive_${f//-/_}"
  echo "evidence: $(evidence_dir)"
  [[ $FAILED == 0 ]]
}

cmd_stop() {
  if [[ -f "$WORK/pid" ]]; then
    local pid; pid="$(cat "$WORK/pid")"
    if kill -0 "$pid" 2>/dev/null; then kill "$pid"; for _ in $(seq 1 15); do kill -0 "$pid" 2>/dev/null || break; sleep 1; done; fi
    kill -0 "$pid" 2>/dev/null && die "pid $pid still alive"
    [[ -f "$WORK/run-id" ]] && cp "$WORK/app.log" "$(evidence_dir)/app.log" 2>/dev/null || true
    rm -f "$WORK/pid" "$WORK/port"; echo "stopped pid $pid"
  else echo "nothing running"; fi
}

cmd_clean() { cmd_stop; rm -rf "$WORK"; echo "removed $WORK (evidence kept in $EVIDENCE_ROOT)"; }

case "${1:-}" in
  build) cmd_build ;;
  launch) shift; cmd_launch "$@" ;;
  doctor) cmd_doctor ;;
  drive) shift; cmd_drive "$@" ;;
  get) shift; get "$@"; headers "$1" "$2"; body "$1" "$2" ;;
  stop) cmd_stop ;;
  clean) cmd_clean ;;
  *) sed -n 2,3p "$0"; exit 2 ;;
esac
