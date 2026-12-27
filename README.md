# Tenant subscriptions

The master administrator manually grants one calendar month per activation or renewal. An early renewal extends the existing expiry; an expired or new tenant starts from the renewal time. Expiry is an exclusive UTC instant. A retry using an outdated expiry is rejected instead of granting another month.

## Deployment and rollout

1. Back up the existing subscription database. Review existing `subscription` records: they remain untouched but are **not imported** into the new entitlement table. If any exist, the master must explicitly acknowledge this in the web screen. Reconcile any paid time before activating enforcement; do not assume the old records were unused.
2. Provision `hms_subscription_db` and an application database user. Supply `SUBSCRIPTION_DB_URL`, `SUBSCRIPTION_DB_USER`, and `SUBSCRIPTION_DB_PASSWORD` through the deployment's secret management. Do not commit credentials. The original local settings were preserved under `.local/`; this directory is ignored and must not be included in an image or repository.
3. Run the tests against an isolated test database. Package the subscription service with `mvnw.cmd -DskipTests package`, build its `hms-subscription:1.0` image, and rebuild the auth, gateway, and frontend images. Both Compose configurations include the subscription service under the `subscriptions` profile. The service must be able to reach auth and Eureka. Its schema is updated at startup.
4. Start the updated services with `SUBSCRIPTION_ENFORCEMENT_ENABLED=false` and the `subscriptions` profile enabled. Verify the subscription service is registered in Eureka and is reachable through the gateway.
5. Pause tenant creation and sign in as master. On **Subscriptions**, review any legacy warning and initialize the rollout once. Every tenant in the snapshot receives one month from initialization. Resume tenant creation afterwards. Tenants created later require manual activation.
6. Set `SUBSCRIPTION_ENFORCEMENT_ENABLED=true` for **both auth and gateway**, recreate those services, and verify an active tenant, an expired tenant, an existing session, and a master login. The flag defaults to false to prevent a partial rollout from locking users out. Both services need the same setting.

`SUBSCRIPTION_ENFORCEMENT_ENABLED` is an environment-variable name. In a Spring `.properties` file, use `subscription.enforcement.enabled=true` instead. Settings in `application-local.properties` take effect only when the `local` profile is active. Restart both services after changing the setting; Docker containers must be recreated to receive changed environment variables.

The Compose files publish only the frontend and gateway ports. Keep all backend services, subscription service, databases, and discovery inaccessible from outside the trusted service network. Other Compose files, host-installed services, reverse proxies, and cloud ingress rules must be secured separately; a client that can directly reach a backend can bypass gateway enforcement. Do not expose the legacy `/subscriptions` endpoint; its old write operation now returns 410.

## Availability

Auth and each gateway instance cache only an active status previously verified with the subscription service. During an outage, they may use that status for less than 24 hours from verification and never at or past the recorded expiry. A restart loses the cache. With no valid cache, they return `SUBSCRIPTION_UNAVAILABLE` (503), not an expired message. An explicit expired response clears the cached status. Renewal is checked on the next request while the service is available.

This is manual subscription management, not payment processing. The subscription service directory is not currently a Git repository; arrange version control and deployment of it and the shared Compose files separately.
