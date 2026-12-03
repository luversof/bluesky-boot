# Dev-check endpoints

With `bluesky-boot.dev-check.enabled=true` and `bluesky-boot-autoconfigure-devcheck` on the classpath, bluesky-boot exposes read-only JSON under `/_check/blueskyBoot/core/**` and `/_check/blueskyBoot/messageSource/**`. These show the bound properties per module, the active profiles, the current locale, and the contexts. When the flag is off they must not exist at all, not even without the prefix.

## Sub-features

- `devcheck-module-properties` makes `/_check/blueskyBoot/core/blueskyModulePropertiesMap` list every module-properties bean with each module merged.
- `devcheck-off` makes the same endpoints answer 404, with and without the `/_check` prefix, when disabled.
- Other endpoints (`activeProfiles`, `coreProperties`, `currentLocale`, `blueskyContext`, `messageSource/*`) are reachable but not asserted yet.

## How to get to it (user POV)

- Open `http://<module host>/_check/blueskyBoot/core/<name>` on a running app with dev-check enabled.

## Driving it with verify.sh

Preconditions: baseline launch for `devcheck`. `launch --bluesky-boot.dev-check.enabled=false` for `devcheck-off`.

- **Bound config.** Run `verify.sh drive devcheck`. Status 200. The domain map has `"webUrls":["http://alpha.verify.test/"]`, and the locale map has beta `"enabledLocales":["en-US"]`.
- **Disabled.** Run `verify.sh stop`, then `verify.sh launch --bluesky-boot.dev-check.enabled=false`, then `verify.sh drive devcheck-off`. Both `/_check/blueskyBoot/core/activeProfiles` and `/blueskyBoot/core/activeProfiles` give 404.
- **Proof.** The full JSON is in the evidence dir as `alpha.verify.test__check_blueskyBoot_core_blueskyModulePropertiesMap.body`.

## Gotchas

- The prefix `/_check` comes from the devcheck library (`bluesky-boot.dev-check.path-prefixes`). With dev-check on, the bare path `/blueskyBoot/core/...` is 404, which is correct.
- The response is a large JSON object (about 10 KB). Grep the specific key you changed, because matching the module name alone passes on almost anything.
