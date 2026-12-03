# ProblemDetail errors

When a controller throws `BlueskyException`, `CoreMvcExceptionHandler` answers with the exception's status and an RFC 9457 body (`application/problem+json`). The body carries `result.errorCode` and `result.exceptionClassName`.

## Sub-features

- `problem-status` uses the status given to the exception (409 here), not 500.
- `problem-body` returns `application/problem+json` with `status`, `title`, and `result.errorCode`.
- `problem-message` resolves a message code through the module's MessageSource. Not driven yet, because the app has no message files.

## How to get to it (user POV)

- Call an endpoint that throws `BlueskyException`. The app maps `GET /verify/error` to `new BlueskyException("VERIFY_ERROR", 409)`.

## Driving it with verify.sh

Preconditions: baseline launch. `doctor` passes.

- **Error response.** Run `verify.sh drive problem-detail`. `GET /verify/error` with `Accept: application/json` returns `409` and `application/problem+json`, and the body has `"status":409`.
- **Proof.** Seen 12-03: `{"status":409,"title":"Conflict","result":{"displayableMessage":false,"errorCode":"VERIFY_ERROR","exceptionClassName":"BlueskyException",...}}`.

## Gotchas

- 4xx errors log at WARN and 5xx at ERROR, filtered by `bluesky-boot.core.log-excluded-exceptions`. Check `app.log` in the evidence dir when a change touches logging.
- `message` is null because there is no `VERIFY_ERROR` message code. Add a message file before you assert on the message text.
