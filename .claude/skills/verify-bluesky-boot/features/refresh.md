# Property refresh

With `bluesky-boot.cloud.refresh.enabled=true` (off by default) and spring-cloud-context and actuator on the classpath, `POST /actuator/blueskyRefresh` reads the config again and updates the bluesky properties without a restart. It returns the keys that changed. Only the module, group and parent properties are updated. Other beans keep their values, even when their key is in the answer.

## Sub-features

- `refresh-changed` applies an edited value and drops the old one.
- `refresh-removed` puts a removed key back to its default, or to the value of a lower-priority source.
- `refresh-keys` returns the changed keys as a JSON array.
- `refresh-off` answers 404 when the property is off.

## How to get to it (user POV)

- Edit an external config file or the config server, then send `POST /actuator/blueskyRefresh`. The endpoint must be in `management.endpoints.web.exposure.include`.

## Driving it with verify.sh

Preconditions: baseline launch for `refresh`. `launch --bluesky-boot.cloud.refresh.enabled=false` for `refresh-off`.

- **Edit and remove.** Run `verify.sh drive refresh`. `launch` writes `$WORK/runtime.properties` with alpha's `dev-domains=http://old.verify.test/`, and the app imports that file. The drive changes it to `new.verify.test`, refreshes, and checks that `new` gives `"alpha"` and `old` gives `null`. Then it removes the key, refreshes, and checks that `new` gives `null`. At the end it restores the file.
- **Off.** Run `verify.sh drive refresh-off`. The POST gives 404.
- **Proof.** `result.txt` has 8 PASS lines under `== drive refresh`.

## Gotchas

- An edit does nothing before the POST. The drive checks this too.
- Switches such as `static-resource-cache.enabled`, `dev-check.enabled` and `resolve-type` need a restart.
- A config that fails to load answers 500 and the properties keep their previous values. Fix the file and send the POST again.
- Removing a key works only while its file still has another key. Seen 12-23: after the whole file was emptied or deleted, refresh returned `[]` and the old values stayed. Spring Cloud's `ConfigDataContextRefresher` replaces and adds property sources but never removes one.
