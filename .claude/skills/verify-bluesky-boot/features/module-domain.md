# Module by domain

One app can serve several modules (sites). A module is declared by its name in `bluesky-boot.core.module-names` or by settings under `bluesky-boot.core.modules.<name>`. With `bluesky-boot.core.resolve-type=domain` (the default), bluesky-boot picks the module whose `bluesky-boot.web.domain.modules.<name>.web` (also `web-urls`, `mobile-web`, `mobile-web-urls`, `dev-domains`) has the request host. `BlueskyContextHolder` gives the name for that request.

## Sub-features

- `domain-match` maps each configured host to its module name.
- `domain-unknown` leaves the module name `null` for a host that no module lists, and for a shared host when no URL path matches.
- `domain-path` picks the module whose URL path is the longest prefix of the request path when several modules share a host. The path comes from the URL itself, for example `web-urls=http://host/shop`. It matches whole segments: `/shop` does not match `/shopping`. When only one module lists the host, its URL path is ignored.
- `path-pattern` uses `resolve-type=domain-add-path-pattern` or `add-path-pattern` with `bluesky-boot.web.domain.modules.<name>.add-path-patterns`. The most specific Ant pattern wins. The first one filters by host and uses patterns only when modules share it. The second one ignores the host. It needs its own launch, and no drive function covers it.

## How to get to it (user POV)

- Send a request with a `Host` that one module's web URL names.

## Driving it with verify.sh

Preconditions: baseline launch. `doctor` passes.

- **Hosts and paths.** Run `verify.sh drive module-domain`. It sends `GET /verify/context` with these hosts under `.verify.test`: `alpha` and `m.alpha` give `"alpha"`, `beta` gives `"beta"`, `other` gives `null`, `path` gives `"shop"` (`/verify` beats `/`), `edge` gives `"main"` (`/ver` does not match `/verify`).
- **Path patterns.** Run `verify.sh stop`, then `verify.sh launch --bluesky-boot.core.resolve-type=domain-add-path-pattern "--bluesky-boot.web.domain.modules.main.add-path-patterns=/**" "--bluesky-boot.web.domain.modules.shop.add-path-patterns=/verify/**"`, then `verify.sh get path.verify.test /verify/context`. The answer has `"moduleName":"shop"`, and `alpha.verify.test` still gives `"alpha"`. With `add-path-pattern` every host gives `"shop"`.
- **Proof.** `result.txt` has 9 PASS lines under `== drive module-domain`. `transcript.txt` has every request.

## Gotchas

- The resolver compares `request.getServerName()`, which comes from the `Host` header. A plain curl to `127.0.0.1` resolves no module.
- A host that is not configured is not an error. The request goes on with `moduleName` null, so assert on the name, not only on the status.
- An app with exactly one module gets that module for every host. Test an unknown host with two or more modules.
- The module is resolved once per request, on the first read. An ERROR or ASYNC dispatch keeps the module of the original path: `/verify/send-error` on `path.verify.test` shows `shop` in the answer of `/error`. `NotSupportedBrowserInterceptor` reads module properties before every controller, so a controller request always resolves it.
- Write `resolve-type` in lower case with hyphens. `ADD_PATH_PATTERN` matches no resolver bean and the app does not start.
- `bluesky-boot.web.domain.modules.<name>` alone does not declare a module. The startup log warns that its settings are ignored, and its host gives `null`. To check, launch with `--bluesky-boot.web.domain.modules.ghost.web=http://ghost.verify.test/`: `ghost` gives `null` and the other hosts work as before.
