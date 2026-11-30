# ArchLens Android

Native Kotlin + Jetpack Compose client for the existing ArchLens FastAPI service.

## Current slice

- Native Kotlin + Jetpack Compose + Material 3, with presentation, domain, data, and networking layers.
- Navigation for dashboard, repositories, architecture explorer, findings, AI assistant, and settings.
- System, light, and dark appearance modes persisted with Preferences DataStore and applied immediately.
- Hilt dependency injection and a Retrofit/OkHttp probe for the FastAPI `/openapi.json` endpoint.
- Configurable backend URL, defaulting to `http://127.0.0.1:8000/` with ADB reverse port forwarding.
- Empty states rather than fabricated repository metrics, findings, graph nodes, or AI answers.

The live FastAPI OpenAPI contract is inspected for repository import, dashboard,
architecture graph, RAG, and impact endpoints. New role, guardrail, and
notification server routes are documented below and are not assumed to exist.

## Open in Android Studio

Open this folder as a Gradle project, let Android Studio sync, and run the `app` configuration on an emulator. The project uses Java 17, min SDK 26, compile SDK 35, and application ID `com.archlens.app`.

The checked-in Gradle 8.9 wrapper can build the debug APK with
`.\gradlew.bat :app:assembleDebug` from PowerShell.

## Backend boundary

The Ubuntu backend remains outside this project. The Android app keeps
`127.0.0.1:8000/` as its development URL and supports ADB reverse port
forwarding. Use HTTPS for a remote backend.

## Kubernetes preparation

An opt-in deployment scaffold is in [`deployment/`](./deployment/README.md).
It leaves the working Ubuntu VM untouched and uses example configuration until
the FastAPI source, OpenAPI contract, worker entrypoint, and persistence
requirements are available. It is not production-ready.

## Roles, notifications, and guardrails

The Android app now persists a `DEVELOPER` or `ENGINEERING_MANAGER` role in
DataStore and applies a central `AppPermissions` policy to role-appropriate UI
actions. This is an app UX role and is not authentication or authorization.
Backend operations must enforce roles independently with authenticated server
identity.

Guardrail policies are currently device-local DataStore configuration. The
app evaluates circular dependencies, coupling above a configured threshold,
isolated nodes, forbidden dependencies/imports, and configured module
boundaries using the existing `/dashboard/{repository}` and
`/architecture/{repository}` responses. The existing backend does not expose
per-component complexity values or an explicit circular-edge result, so
maximum-complexity is a policy shell until per-component complexity is added
to a real backend response. Circular dependencies are detected from directed
graph edges; coupling is counted from distinct incoming and outgoing graph
neighbors when the graph is available. Forbidden dependency/import policies
match exact graph IDs or labels rather than substrings. Boundary policies can
prohibit source-to-target, target-to-source, or both directions; previously
saved policies without a direction retain the legacy source-to-target behavior.
Local guardrail edits require non-negative thresholds and, when graph data is
loaded, exact component references. Boundary rules still describe a configured
pairwise edge constraint, not inferred architectural layers, because the
backend graph provides no layer or module-boundary metadata.

The notification center stores de-duplicated guardrail-derived notifications
locally and can create Android notifications after Android notification
permission is granted. There is no real-time backend event delivery. The
app does not poll or pretend to receive live events.

### Required backend additions

The following endpoints are genuinely necessary for shared policies,
server-side role authorization, and real-time notifications:

| Method | Endpoint | Purpose |
| --- | --- | --- |
| `GET` | `/me/permissions` | Return authenticated role and allowed permissions |
| `GET/POST/PUT/DELETE` | `/guardrails` and `/guardrails/{id}` | Shared policy CRUD |
| `GET` | `/guardrails/{repository}/violations` | Persisted/current violation evaluation |
| `GET` | `/notifications` | Fetch backend notification events |
| `PATCH` | `/notifications/{id}/read` | Persist read/unread state |
| `POST` | `/notifications/device-token` | Register push delivery only if FCM/APNs is introduced |

Suggested guardrail request JSON:

```json
{
  "name": "Maximum order-service coupling",
  "rule": "MAX_COMPONENT_COUPLING",
  "description": "The order service must remain below the configured coupling threshold.",
  "repository": "ecommerce",
  "source_module": "order_service",
  "target_module": null,
  "threshold": 5,
  "severity": "HIGH",
  "enabled": true
}
```

Suggested guardrail response JSON:

```json
{
  "id": "guardrail-uuid",
  "name": "Maximum order-service coupling",
  "rule": "MAX_COMPONENT_COUPLING",
  "description": "The order service must remain below the configured coupling threshold.",
  "repository": "ecommerce",
  "source_module": "order_service",
  "target_module": null,
  "threshold": 5,
  "severity": "HIGH",
  "enabled": true
}
```

Suggested notification response JSON:

```json
{
  "id": "notification-uuid",
  "title": "Circular dependency detected",
  "description": "A cycle violates the repository guardrail.",
  "severity": "CRITICAL",
  "timestamp": "2026-11-24T02:00:00Z",
  "repository": "auth_system",
  "related_component": "auth_service",
  "destination": "guardrails",
  "is_read": false
}
```

Backend persistence should include authenticated principal/role mappings,
guardrail policies, repository/module scope, violations, notification events,
read state, and optional push-device registrations. Manager mutation endpoints
must enforce server-side role checks; Android role hiding alone is not secure.
