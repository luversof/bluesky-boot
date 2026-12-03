#!/usr/bin/env bash
# verify-bluesky-boot helper. Usage: verify.sh build|launch [app args...]|doctor|drive <feature>|stop|clean
# Env: VERIFY_WORK (instance dir), VERIFY_EVIDENCE (proof root, survives clean).
set -euo pipefail

SKILL_DIR="$(cd "$(dirname "$0")" && pwd)"
REPO_BUILD="$(cd "$SKILL_DIR/../../../bluesky-boot-build" && pwd)"
WORK="${VERIFY_WORK:-$HOME/.bluesky-qa/verify-bluesky-boot/work}"
EVIDENCE_ROOT="${VERIFY_EVIDENCE:-$HOME/.bluesky-qa/verify-bluesky-boot/evidence}"
M2_TAIL="$HOME/.m2/repository"
MVN_REPO=(-Dmaven.repo.local="$WORK/m2" -Dmaven.repo.local.tail="$M2_TAIL")

die() { echo "FAIL: $*" >&2; exit 1; }
port() { cat "$WORK/port" 2>/dev/null || die "no port file; run launch first"; }
evidence_dir() {
  local id; id="$(cat "$WORK/run-id" 2>/dev/null || die "no run-id; run launch first")"
  mkdir -p "$EVIDENCE_ROOT/$id"; echo "$EVIDENCE_ROOT/$id"
}
# get <host> <path> [curl args...] -> prints "status<TAB>content-type" and saves body+headers to evidence
get() {
  local host="$1" path="$2"; shift 2
  local dir; dir="$(evidence_dir)"
  local name; name="$(echo "$host$path" | tr -c 'A-Za-z0-9._-' '_')"
  local out
  out="$(curl -s -o "$dir/$name.body" -D "$dir/$name.headers" -w '%{http_code}\t%{content_type}' \
    -H "Host: $host" "$@" "http://127.0.0.1:$(port)$path")"
  { echo "> GET http://$host$path $*"; echo "< $out"; cat "$dir/$name.body"; echo; echo; } >> "$dir/transcript.txt"
  echo "$out"
}
body() { cat "$(evidence_dir)/$(echo "$1$2" | tr -c 'A-Za-z0-9._-' '_').body"; }
expect() { # expect <label> <actual> <pattern>
  # full bodies live in the evidence dir; console shows the first 160 chars
  if [[ "$2" =~ $3 ]]; then echo "PASS $1: ${2:0:160}" | tee -a "$(evidence_dir)/result.txt"
  else echo "FAIL $1: got '${2:0:160}', want /$3/" | tee -a "$(evidence_dir)/result.txt"; FAILED=1; fi
}

cmd_build() {
  mkdir -p "$WORK"
  echo "== install bluesky-boot working tree into $WORK/m2 (never ~/.m2)"
  (cd "$REPO_BUILD" && mvn -o -q "${MVN_REPO[@]}" install -DskipTests -Dspotless.check.skip=true) \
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
  date +%Y%m%d-%H%M%S > "$WORK/run-id"; rm -f "$WORK/port"
  java -jar "$jar" "$@" > "$WORK/app.log" 2>&1 &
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
}
drive_locale() {
  get alpha.verify.test /verify/context -H 'Accept-Language: en-US' >/dev/null
  expect "alpha locale" "$(body alpha.verify.test /verify/context)" '"locale":"ko_KR"'
  get beta.verify.test /verify/context -H 'Accept-Language: ko-KR' >/dev/null
  expect "beta locale" "$(body beta.verify.test /verify/context)" '"locale":"en_US"'
}
drive_devcheck() {
  local path=/_check/blueskyBoot/core/blueskyModulePropertiesMap
  expect "devcheck status" "$(get alpha.verify.test $path)" '^200'
  expect "devcheck alpha domain" "$(body alpha.verify.test $path | grep -o '"webUrls":\["http://alpha[^]]*\]')" 'alpha\.verify\.test'
  expect "devcheck beta locale" "$(body alpha.verify.test $path | grep -o '"enabledLocales":\["en-US"\]')" 'en-US'
}
drive_devcheck_off() { # needs: launch --bluesky-boot.dev-check.enabled=false
  expect "off: prefixed path" "$(get alpha.verify.test /_check/blueskyBoot/core/activeProfiles)" '^404'
  expect "off: bare path" "$(get alpha.verify.test /blueskyBoot/core/activeProfiles)" '^404'
}
drive_problem_detail() {
  expect "error status+type" "$(get alpha.verify.test /verify/error -H 'Accept: application/json')" '^409.application/problem\+json'
  expect "error body" "$(body alpha.verify.test /verify/error)" '"status":409'
}

cmd_drive() {
  local f="${1:-}"; FAILED=0
  declare -F "drive_${f//-/_}" >/dev/null || die "unknown feature '$f' (module-domain|locale|devcheck|devcheck-off|problem-detail)"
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
  stop) cmd_stop ;;
  clean) cmd_clean ;;
  *) sed -n 2,3p "$0"; exit 2 ;;
esac
