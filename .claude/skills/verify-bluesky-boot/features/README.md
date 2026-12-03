# bluesky-boot verification map

This folder is the maintained source for checking what a consuming Spring Boot app gets from bluesky-boot. Read this index first, then follow the feature file that matches the change.

## Baseline preconditions

- Run `verify.sh build` after the last source change, then `verify.sh launch`.
- `verify.sh doctor` passes. The app jar must carry the working-tree `bluesky-boot` jar.
- The baseline config is `app/src/main/resources/application.properties`. It declares modules `alpha` (host `alpha.verify.test`, locale `ko_KR`) and `beta` (host `beta.verify.test`, locale `en_US`), with `bluesky-boot.dev-check.enabled=true`.
- Never drive an instance this run did not start, such as a bluesky-project service on a fixed port.

## Driving conventions

- All requests go to `http://127.0.0.1:<port>`. The `Host` header chooses the module. No hosts file entry is needed.
- `/verify/context` returns `{"moduleName":…, "locale":…}`. These are the values the library put on the request.
- Change config with `launch --key=value`, not by editing the copy in `$WORK/app`.

## Proof and skip reporting

- A proof is the `result.txt` PASS lines, plus the matching entries in `transcript.txt` under the evidence dir.
- Report a feature that needs a different launch (for example `devcheck-off`) with the launch args you used.
- Do not report a sub-feature as verified when only another sub-feature ran.

## Feature entry contract

Each feature file has an H1 and one paragraph, then four H2s in this order: `Sub-features`, `How to get to it (user POV)`, `Driving it with verify.sh`, `Gotchas`.

## Features

- [Module by domain](./module-domain.md): the request host picks the module.
- [Per-module locale](./locale.md): each module's `enabled-locales` sets the request locale.
- [Dev-check endpoints](./devcheck.md): the `/_check/blueskyBoot/**` endpoints when enabled, and 404 when disabled.
- [ProblemDetail errors](./problem-detail.md): a `BlueskyException` becomes `application/problem+json`.
