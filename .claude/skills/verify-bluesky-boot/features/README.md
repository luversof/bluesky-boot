# bluesky-boot verification map

This folder is the maintained source for checking what a consuming Spring Boot app gets from bluesky-boot. Read this index first, then follow the feature file that matches the change.

## Baseline preconditions

- Run `verify.sh build` after the last source change, then `verify.sh launch`.
- `verify.sh doctor` passes. The app jar must carry the working-tree `bluesky-boot` jar.
- The baseline config is `app/src/main/resources/application.properties`. It declares modules `alpha` (host `alpha.verify.test`, locale `ko_KR`), `beta` (host `beta.verify.test`, locale `en_US`), `gamma` (two locales with the cookie and header handlers), and `main` and `shop` (same hosts, different URL paths). Dev-check, the static file cache and the refresh endpoint are on.
- Never drive an instance this run did not start, such as a bluesky-project service on a fixed port.

## Driving conventions

- All requests go to `http://127.0.0.1:<port>`. The `Host` header chooses the module. No hosts file entry is needed.
- Send one request by hand with `verify.sh get <host> <path> [curl args]`. It prints the headers and body and adds them to the transcript.
- `/verify/context` returns `{"moduleName":…, "locale":…}`. These are the values the library put on the request.
- Change config with `launch --key=value`, not by editing the copy in `$WORK/app`.

## Proof and skip reporting

- A proof is the `result.txt` PASS lines, plus the matching entries in `transcript.txt` under the evidence dir.
- Report a feature that needs a different launch (`devcheck-off`, `static-cache-off`, `refresh-off`; one launch with all three switches off covers them) with the launch args you used.
- Do not report a sub-feature as verified when only another sub-feature ran.

## Feature entry contract

Each feature file has an H1 and one paragraph, then four H2s in this order: `Sub-features`, `How to get to it (user POV)`, `Driving it with verify.sh`, `Gotchas`.

## Features

- [Module by domain](./module-domain.md): the request host picks the module.
- [Per-module locale](./locale.md): each module's `enabled-locales` sets the request locale.
- [Dev-check endpoints](./devcheck.md): the `/_check/blueskyBoot/**` endpoints when enabled, and 404 when disabled.
- [ProblemDetail errors](./problem-detail.md): exceptions become `application/problem+json` or the HTML error page, and old browsers are refused.
- [Static file cache](./static-cache.md): css and js get an ETag and end in 304 when unchanged.
- [Property refresh](./refresh.md): `POST /actuator/blueskyRefresh` applies edited config without a restart.
