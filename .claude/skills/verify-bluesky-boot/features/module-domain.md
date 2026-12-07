# Module by domain

One app can serve several modules (sites). With `resolve-type=DOMAIN` (the default), bluesky-boot picks the module whose `bluesky-boot.web.domain.modules.<name>.web` (also `web-urls`, `mobile-web-urls`, `dev-domains`) has the request host. It stores the name in `BlueskyContextHolder` for that request.

## Sub-features

- `domain-match` maps each configured host to its module name.
- `domain-unknown` leaves the module name `null` for a host that no module lists.
- `domain-path` picks the module with the longest matching URL path when two modules share a host. Not driven yet.

## How to get to it (user POV)

- Send a request with a `Host` that one module's web URL names.

## Driving it with verify.sh

Preconditions: baseline launch. `doctor` passes.

- **Match alpha.** Run `verify.sh drive module-domain`. `GET /verify/context` with `Host: alpha.verify.test` gives 200 and `"moduleName":"alpha"`.
- **Match beta.** The same run sends `Host: beta.verify.test` and gets `"moduleName":"beta"`.
- **Unknown host.** Run `curl -s -H 'Host: other.verify.test' http://127.0.0.1:$(cat $WORK/port)/verify/context` by hand. Seen 12-03: `{"moduleName":null,"locale":"ko_KR"}` with status 200.
- **Proof.** `result.txt` has 4 PASS lines under `== drive module-domain`. `transcript.txt` has both requests.

## Gotchas

- The resolver compares `request.getServerName()`, which comes from the `Host` header. Curl to `127.0.0.1` with no `Host` header resolves no module.
- A host that is not configured is not an error. The request goes on with `moduleName` null, so assert on the name, not only on the status.
- The module is resolved lazily: only when something reads module properties during the request.
