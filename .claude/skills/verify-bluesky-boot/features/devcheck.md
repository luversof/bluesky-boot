# Dev-check endpoints

With `bluesky-boot.dev-check.enabled=true` and `bluesky-boot-autoconfigure-devcheck` on the classpath, bluesky-boot exposes read-only GET endpoints under `/_check/blueskyBoot/core/**` and `/_check/blueskyBoot/messageSource/**`. These show the bound properties per module, single properties, messages, the active profiles, the current locale, and the contexts. When the flag is off (the default) they must not exist at all, not even without the prefix.

## Sub-features

- `devcheck-module-properties` makes `/_check/blueskyBoot/core/blueskyModulePropertiesMap` list every module-properties bean with each module merged.
- `devcheck-property` returns one property at `core/property?key=<name>` as bare text, although the content type says `application/json`. The value is `******` when the key contains `password`, `secret`, `key`, `token` or `credential`.
- `devcheck-messages` lists messages at `messageSource/messageSources?searchKeyword=<part of key>` in the request's locale. `messageSource/messageSourcesByLocale?locale=<tag>&searchKeyword=` does it for a given locale.
- `devcheck-off` makes the endpoints answer 404, with and without the `/_check` prefix, when disabled.
- Reachable but not asserted: the other `core/*` endpoints (such as `activeProfiles`, `coreProperties`, `currentLocale`, `blueskyContext`) and `messageSource/messageSource`.
- `/_check/blueskyBoot/jdbc/**` and `/_check/blueskyBoot/security/crypto/**` exist only in an app with spring-jdbc or bluesky-boot-crypto. This app has neither.

## How to get to it (user POV)

- Open `http://<module host>/_check` on a running app with dev-check enabled. It redirects to `/_check/index`, the HTML list of the dev-check controllers. `/_check/devCheckInfoList` is the same list as JSON.
- Or open `/_check/blueskyBoot/core/<name>` directly.

## Driving it with verify.sh

Preconditions: baseline launch for `devcheck`. `launch --bluesky-boot.dev-check.enabled=false` for `devcheck-off`.

- **Enabled.** Run `verify.sh drive devcheck`. The domain map has `"webUrls":["http://alpha.verify.test/"]`, and the locale map has beta `"enabledLocales":["en-US"]`. The bare path without `/_check` gives 404. `verify.api-token` shows `******`. The message search returns only `BlueskyException.beta.VERIFY_ERROR`. `verify.only.ko` exists only in `messages/verify_ko.properties`: `alpha` (`ko_KR`) lists it, and `messageSourcesByLocale?locale=en-US` leaves it out.
- **Disabled.** Run `verify.sh stop`, then `verify.sh launch --bluesky-boot.dev-check.enabled=false`, then `verify.sh drive devcheck-off`. All three paths give 404.
- **Proof.** The full JSON is in the evidence dir as `alpha.verify.test__check_blueskyBoot_core_blueskyModulePropertiesMap.body`.

## Gotchas

- The prefix `/_check` comes from the devcheck library (`bluesky-boot.dev-check.path-prefixes`). With dev-check on, the bare path `/blueskyBoot/core/...` is 404, which is correct.
- Of the `/_check/blueskyBoot` endpoints only `core/property` masks secrets. The property maps show bound values as they are.
- The property map is one large JSON object. Grep the specific key you changed, because matching the module name alone passes on almost anything.
- The devcheck jars come from `~/.m2`, not from the sibling `bluesky-boot-devcheck` working tree. A change there is not under test here.
