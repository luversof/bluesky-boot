---
name: verify-bluesky-boot
description: Prove a bluesky-boot (Spring Boot library) change works the way a consuming app sees it. Builds the working tree into a private Maven repo, packages a throwaway Spring Boot MVC consumer app, launches it, and drives it over HTTP with curl (module chosen by Host, per-module locale, dev-check endpoints, ProblemDetail errors, static file cache, property refresh). Use after changing bluesky-boot code or properties, before saying "it works", when unit tests alone do not show the runtime behavior.
---

# verify-bluesky-boot

bluesky-boot is a library, so there is no app to start. Its user is a Spring Boot app that depends on `bluesky-boot-autoconfigure`. This skill builds that app (`app/` here: one controller, one `application.properties`, a few static and message files), runs it on the bluesky-boot working tree, and checks over real HTTP what the library resolved.

Everything goes through `verify.sh` in this folder. Run it from Git Bash:

```bash
S=.claude/skills/verify-bluesky-boot   # relative to the bluesky-boot repo root
$S/verify.sh build                     # install working tree + package app (about 30 s)
$S/verify.sh launch                    # start, wait until ready
$S/verify.sh doctor                    # is this instance worth driving?
$S/verify.sh drive module-domain       # one feature; see features/README.md
$S/verify.sh get other.verify.test /verify/context   # one request by hand
$S/verify.sh stop                      # stop the app; evidence is kept
$S/verify.sh clean                     # stop + delete work dir (m2, app copy); evidence is kept
```

## Launch

- `build` runs `mvn -o install -DskipTests -Dspotless.check.skip=true` for the modules the app needs in `bluesky-boot-build/`, with `-Dmaven.repo.local=$WORK/m2 -Dmaven.repo.local.tail=~/.m2/repository`. Installs go only to `$WORK/m2`. `-Daether.artifactResolver.snapshotNormalization=false` keeps Maven from rewriting `*-SNAPSHOT.jar` files inside `~/.m2`, which also failed while a running app held the jar. Never install bluesky-boot into `~/.m2`, because other workspace repos would pick up the unfinished SNAPSHOT. It then copies `app/` to `$WORK/app` and runs `mvn package`. Re-run `build` after every source change. `launch` does not rebuild.
- `launch [--key=value ...]` runs `java -jar` on the repackaged jar with `server.port=0`. Extra args go to Spring as overrides, for example `launch --bluesky-boot.dev-check.enabled=false`. The JVM runs with a French locale, so an answer never matches by accident of the machine's own locale.
- Ready = the log line `Started VerifyApplication`. The port comes from `Tomcat started on port N`. It waits up to 60 s and prints `READY pid=… port=… run-id=…`. No database or seed data is needed. All state is in `application.properties` and `$WORK/runtime.properties`, which `launch` writes for the refresh drive.
- `$WORK` defaults to `~/.bluesky-qa/verify-bluesky-boot/work`. Set `VERIFY_WORK` to an absolute path to run a second instance side by side. It needs its own `build`. The port is random and the run-id has the process id, so instances never collide. `launch` refuses to start when its own pid file shows a live instance.

## Doctor

`verify.sh doctor` is read-only and exits non-zero when any check is `bad`:

- The process in `$WORK/pid` is alive.
- A port file exists, and `GET /verify/context` with `Host: alpha.verify.test` answers 200 on that port.
- The `bluesky-boot` jar inside the app jar has the same sha256 as `bluesky-boot-build/bluesky-boot/target/bluesky-boot-4.2.0-SNAPSHOT.jar`. A mismatch means the app runs stale code. Run `build` again.

## Drive

`verify.sh drive <feature>` sends curl requests to `127.0.0.1:<port>`. The `Host` header picks the module, because `DomainModuleNameResolver` matches `request.getServerName()`. Features: `module-domain`, `locale`, `devcheck`, `problem-detail`, `static-cache`, `refresh`, and `devcheck-off`, `static-cache-off`, `refresh-off` on a launch with that switch off. Each prints `PASS`/`FAIL` lines and exits non-zero on any FAIL. The recipes and their meaning are in `features/`.

To check a new behavior, add a `drive_<name>` function to `verify.sh` and a feature file. Use the `get <host> <path> [curl args]` and `expect <label> <value> <regex>` helpers. When the behavior needs config, add it to `app/src/main/resources/application.properties` or pass it as `launch` args. When it needs a new endpoint, add it to `app/src/main/java/verify/VerifyApplication.java`.

## Evidence

- Location: `~/.bluesky-qa/verify-bluesky-boot/evidence/<run-id>/` (set `VERIFY_EVIDENCE` to move it). Each `launch` makes a new run-id.
- `transcript.txt` holds every request with its host, path and curl args, plus the response status, headers and body. There is also one `.body` and one `.headers` file per host and path, from the last request. `result.txt` holds the PASS/FAIL lines. `stop` copies `app.log` there too.
- Proof standards: go through real HTTP into the packaged app, not through `ApplicationContextRunner` or by setting holders directly. Check the resolved state (`moduleName`, `locale`, status, content type) and the config the library bound (dev-check property maps), not only "200". When a change touches startup or binding, read `app.log` in the evidence dir for warnings.

## Cleanup

- `stop` kills only the pid this script started, waits up to 15 s, then fails if the pid is still alive.
- `clean` = `stop`, then delete `$WORK`, which holds the private m2, the app copy and the log. Evidence is never deleted. Remove old evidence dirs by hand when they pile up.
- After a failed run, still run `stop`, so no java process keeps a port open.

## Not covered

DataSource routing, JPA, htmx, TextEncryptor, the UUID generator and the HTTP client helpers (`BlueskyClientResponseErrorHandler`, `PageableHttpServiceArgumentResolver`) are not mapped yet. The consumer app has no DB. To add one of these, put the dependency in `app/pom.xml` and an in-memory DB (`hsqldb` is already managed by the parent) in `application.properties`.
