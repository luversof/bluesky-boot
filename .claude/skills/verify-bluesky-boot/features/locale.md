# Per-module locale

Each module can declare its own `bluesky-boot.locale.modules.<name>.enabled-locales`. The first enabled locale is the module default. A module without a list uses `bluesky-boot.locale.enabled-locales`, and without that the JVM locale. The request `Locale` that Spring MVC passes to controllers follows the resolved module.

By default nothing reads the cookie or `Accept-Language`. An app turns that on in two steps. `bluesky-boot.web.locale.context-resolver.preset` (`basic` = cookie then header, `cookie`, `accept-header`) picks the handlers. `bluesky-boot.web.locale.resolve-handler.{cookie,accept-header}.set-representative-condition` lets a handler's answer count. The cookie handler also needs `bluesky-boot.web.cookie.name`.

## Sub-features

- `locale-module-default` gives each module its own locale.
- `locale-single` keeps the only enabled locale, whatever the request asks for.
- `locale-accept-header` picks the requested locale when the module enables it, else the module default. With `locale-resolve-info-condition=accept-header` the same language is enough: `en-GB` gives `en_US`.
- `locale-cookie` picks the locale in the cookie named by `bluesky-boot.web.cookie.name`, before the header. It must match an enabled locale exactly: `en` gives the module default.
- Writing the cookie, the `external-cookie` handler and `pre-locale-resolve-info-condition` are not driven yet.

## How to get to it (user POV)

- Request any MVC endpoint on a module host. Controllers receive the module's `Locale`.

## Driving it with verify.sh

Preconditions: baseline launch. `doctor` passes. Run `verify.sh drive locale`.

- **One locale.** `alpha` (`ko_KR`) and `beta` (`en_US`) keep their locale although `Accept-Language` asks for the other one.
- **Two locales.** `gamma` enables `ko_KR,en_US` with preset `basic`. No header gives `ko_KR`. `Accept-Language: en-US` gives `en_US`. Cookie `LOCALE=en-US` beats `Accept-Language: ko-KR`. A disabled locale (`fr-FR`) in the header or cookie gives `ko_KR`. `Accept-Language: en-GB` gives `en_US`, but cookie `LOCALE=en` gives `ko_KR`.
- **Proof.** `result.txt` has 11 PASS lines under `== drive locale`.

## Gotchas

- `launch` starts the JVM with a French locale. `fr_FR` in an answer means no configured locale applied, as on an unknown host.
- Only the `Accept-Language` entry with the highest q is tried. `fr-FR;q=0.5,en-US` gives `en_US`, and `fr-FR,en-US;q=0.8` gives the module default.
- Cookie before header holds because both handlers use `overwrite-if-not-exists`. From source, not driven: with `overwrite` on the header handler, the header wins.
- The dev-check map shows the bound locales as `en-US` (language tag), while `/verify/context` shows `en_US` (`Locale.toString()`).
