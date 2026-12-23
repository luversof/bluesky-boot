# ProblemDetail errors

`CoreMvcExceptionHandler` turns every MVC exception into an RFC 9457 body (`application/problem+json`) with a `result` object: `errorCode`, `exceptionClassName`, `message`, `displayableMessage`, `field`, `object`. A `BlueskyException` keeps its own status (400 if none was given). A request that does not ask for JSON gets the app's HTML error page instead, with the same status, when the app has one.

## Sub-features

- `problem-status` uses the status given to the exception (409 here), not 500.
- `problem-body` returns `application/problem+json` with `status`, `title`, and `result.errorCode`.
- `problem-message` fills `result.message` from the first message code that exists: `BlueskyException.<module>.<errorCode>`, then `BlueskyException.<errorCode>`.
- `problem-html` returns the HTML error page with the error status, not 200.
- `problem-old-browser` answers 400 `NOT_SUPPORTED_BROWSER` to Internet Explorer 5-9. `bluesky-boot.web.check-not-supported-browser=false` turns it off. Static paths such as `/css/**` are excluded.

## How to get to it (user POV)

- Call an endpoint that throws `BlueskyException`. The app maps `GET /verify/error` to `new BlueskyException("VERIFY_ERROR", 409)`.

## Driving it with verify.sh

Preconditions: baseline launch. `doctor` passes. Run `verify.sh drive problem-detail`.

- **JSON error.** `GET /verify/error` with `Accept: application/json` returns 409 and `application/problem+json`. On `alpha` the body has `"errorCode":"VERIFY_ERROR"` and `"message":null`.
- **Message.** On `beta` the same request has `"message":"Beta error text"`, from `app/src/main/resources/messages/verify.properties`.
- **HTML error page.** `Accept: text/html` returns 409 `text/html` with `app/src/main/resources/static/error/409.html`.
- **Old browser.** A `MSIE 8.0` User-Agent gets 400 with `"errorCode":"NOT_SUPPORTED_BROWSER"` on `/verify/context`, and 200 on `/css/verify.css`.
- **Proof.** `result.txt` has 8 PASS lines under `== drive problem-detail`. `transcript.txt` keeps both `/verify/error` answers. The `.body` file has only the last one.

## Gotchas

- 4xx errors log at WARN and 5xx at ERROR. `bluesky-boot.core.log-excluded-exceptions` silences exceptions by simple class name, but not `BlueskyException`, which is always logged. Check `app.log` in the evidence dir when a change touches logging.
- A bare `VERIFY_ERROR` message key is never looked up. The key starts with `BlueskyException.`.
- Message basenames need the `classpath:` prefix, for example `bluesky-boot.message-source.verify=classpath:messages/verify`. Seen 12-23: `messages/verify` without it is not found, and `message` stays null with no warning.
- With an HTML error page in the app, a request without a JSON `Accept` header gets HTML even from a `@RestController`. Send `Accept: application/json` to see the ProblemDetail.
