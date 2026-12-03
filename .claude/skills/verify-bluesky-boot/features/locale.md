# Per-module locale

Each module can declare its own `bluesky-boot.locale.modules.<name>.enabled-locales`. The first enabled locale becomes the module default. The request `Locale` that Spring MVC passes to controllers follows the resolved module.

## Sub-features

- `locale-module-default` gives each module its own locale.
- `locale-ignores-unsupported-header` keeps the module locale when `Accept-Language` asks for a locale the module does not enable.
- `locale-cookie` / `locale-accept-header` handler chains through `bluesky-boot.web.locale.resolve-handler`. Not driven yet.

## How to get to it (user POV)

- Request any MVC endpoint on a module host. Controllers receive the module's `Locale`.

## Driving it with verify.sh

Preconditions: baseline launch. `doctor` passes.

- **alpha stays Korean.** Run `verify.sh drive locale`. A request with `Host: alpha.verify.test` and `Accept-Language: en-US` returns `"locale":"ko_KR"`.
- **beta stays English.** The same run sends `Host: beta.verify.test` and `Accept-Language: ko-KR`, and gets `"locale":"en_US"`.
- **Proof.** `result.txt` has 2 PASS lines under `== drive locale`.

## Gotchas

- An unknown host still gets the parent default `ko_KR`, so `ko_KR` alone does not prove module resolution worked. Use the beta case.
- The dev-check map shows the bound locales as `en-US` (language tag), while `/verify/context` shows `en_US` (`Locale.toString()`).
