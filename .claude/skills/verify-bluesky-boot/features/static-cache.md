# Static file cache

With `bluesky-boot.web.static-resource-cache.enabled=true` (off by default), browsers may keep static files and ask each time whether they changed. An unchanged file ends in 304 without a body. The filter covers `/main.css`, `/favicon.ico`, `/css/*`, `/js/*`, `/fonts/*` and `/webjars/*`.

## Sub-features

- `cache-headers` adds `Cache-Control: no-cache` and a weak `ETag` from the file content.
- `cache-revalidate` answers 304 for the same ETag and 200 with the body for another one.
- `cache-ignores-date` ignores `If-Modified-Since`, because container images give every file the same old date.
- `cache-off` sends neither header when the property is off.
- The session cookie is hidden from these requests, so files under these paths must be public. This is covered by `StaticResourceCacheFilterTests` only.

## How to get to it (user POV)

- Load a page twice and look at the css and js requests in the browser's network tab.

## Driving it with verify.sh

Preconditions: baseline launch for `static-cache`. `launch --bluesky-boot.web.static-resource-cache.enabled=false` for `static-cache-off`.

- **On.** Run `verify.sh drive static-cache`. `/css/verify.css` answers 200 with `no-cache` and `W/"..."`, then 304 with that ETag, 200 with an old ETag, and 200 with only a future `If-Modified-Since`. `/webjars/none.js` is a 404 with `no-cache`, which shows that the filter covers `/webjars/*`. The other paths are not driven.
- **Off.** Run `verify.sh drive static-cache-off`. `/css/verify.css` answers 200 without `ETag` and `Cache-Control`.
- **Proof.** `transcript.txt` has the response headers of every request.

## Gotchas

- This app has no Spring Security. Security adds `no-store` to responses without `Cache-Control`, so test an interaction with it in a real app.
