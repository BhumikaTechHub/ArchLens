# ArchLens Android

Native Kotlin + Jetpack Compose client for the ArchLens FastAPI service.

## Current slice

- Native Kotlin + Jetpack Compose + Material 3, with presentation, domain, data, and networking layers.
- Navigation for dashboard, repositories, architecture explorer, findings, AI assistant, and settings.
- System, light, and dark appearance modes persisted with Preferences DataStore and applied immediately.
- Hilt dependency injection and a Retrofit/OkHttp probe for the FastAPI `/openapi.json` endpoint.
- Configurable backend URL, defaulting to the live Render deployment (`https://archlens-6dxl.onrender.com/`), with local development fallback (`http://127.0.0.1:8000/`) via ADB reverse port forwarding.
- Empty states rather than fabricated repository metrics, findings, graph nodes, or AI answers.

The live FastAPI OpenAPI contract is inspected for repository import, dashboard,
architecture graph, RAG, and impact endpoints. New role, guardrail, and
notification server routes are documented below and are not assumed to exist.

## Open in Android Studio

Open this folder as a Gradle project, let Android Studio sync, and run the `app` configuration on an emulator or physical device. The project uses Java 17, min SDK 26, compile SDK 35, and application ID `com.archlens.app`.

The checked-in Gradle 8.9 wrapper can build the debug APK with
`.\gradlew.bat :app:assembleDebug` from PowerShell.

## Backend & Deployment

The FastAPI backend (`main` branch) is containerized with Docker (`python:3.12-slim` with `git` and `watchdog` dependencies) and supports dynamic `$PORT` binding for cloud hosts while defaulting to port `8000` locally.

- **Production / Cloud (Render):** Deployed at `https://archlens-6dxl.onrender.com` (interactive Swagger docs at `https://archlens-6dxl.onrender.com/docs`). Because Render's free tier spins down after 15 minutes of inactivity, the first request after an idle period may take 30–60 seconds to wake up.
- **Local Kubernetes (Minikube):** Deployed via `k8s-archlens.yaml` (`Deployment` + `ClusterIP` `Service` on port `8000`) and exposed locally with `kubectl port-forward --address 0.0.0.0 service/archlens-api 8000:8000`.
- **Local Development Fallback:** If pointing the Android app to a local backend (`http://127.0.0.1:8000/`), run `adb reverse tcp:8000 tcp:8000` and ensure cleartext traffic is permitted for localhost in `network_security_config.xml`.

An opt-in deployment scaffold is also maintained in [`deployment/`](./deployment/README.md).

## Roles, notifications, and guardrails

The Android app persists a `DEVELOPER` or `ENGINEERING_MANAGER` role in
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