# ArchLens Project Work Summary

**Report prepared:** 25 November 2026  
**Project workspace inspected:** `C:\Desktop\ArchLens-Android`  
**Purpose:** Consolidated record of Android application, backend integration, Guardrails and notifications, Watchdog monitoring work, and Kubernetes preparation.

## 1. Executive Summary

ArchLens is an AI-powered engineering intelligence project with a native Android client connected to an existing FastAPI service. The Android workspace contains a Kotlin/Jetpack Compose application and an opt-in Kubernetes deployment scaffold. The FastAPI backend runs separately (historically described as an Ubuntu VM) and is not checked into this Windows project.

The Android client implements the existing repository-analysis API integrations and has local role selection, guardrails, and role-separated notification feeds. Local Developer/Engineering Manager roles are preferences, not authenticated identities or backend authorization. Guardrail policies, selected active components, notification feeds, read states, and risk snapshots are device-local.

Kubernetes manifests and Dockerfile templates have been prepared, but they are scaffolding, not a deployed service. A real worker deployment, verified health endpoints, production security, backups, monitoring and restore procedures are not present in the scaffold.

The project owner reports having started Watchdog-based monitoring work. **No Watchdog source code, configuration, or monitoring manifests were present in the inspected Android workspace**, and no separate backend checkout was available in the inspected Desktop location. Therefore, this report records Watchdog monitoring as work in progress according to the owner, not as verified or completed implementation.

## 2. Android Application

### Technology and project configuration

- Kotlin, Jetpack Compose and Material 3.
- MVVM-style presentation, domain, data, and networking packages.
- Navigation Compose, lifecycle-aware `StateFlow`, and Kotlin Coroutines.
- Hilt dependency injection.
- Retrofit and OkHttp for FastAPI requests, with connection/read/write/call timeouts.
- Preferences DataStore for app preferences and local security/notification state.
- Application ID / namespace: `com.archlens.app`.
- Minimum SDK: API 26; target and compile SDK: 35.
- Java/Kotlin bytecode target: Java 17.
- Room is not currently used by the inspected app.

### App screens and behavior

The current navigation includes:

- Dashboard with backend health, repository selection, backend-provided metrics and findings.
- Repository management and GitHub URL import.
- Architecture Explorer backed by the returned graph, with graph interaction rather than a static graph screenshot.
- Architecture Findings using backend analyzer results.
- AI Assistant connected to the existing `/ask` route.
- Impact Analysis connected to the existing `/impact-analysis` route.
- Settings for theme, backend URL and local role selection.
- Architecture Guardrails.
- Notification Center and notification detail.

The app supports system/light/dark appearance using the existing theme setup. Loading, empty and error states are used rather than fabricating repository data or AI answers.

### Existing backend integration

`ApiService.kt` and `ArchLensRepositoryImpl.kt` call these existing routes:

| Method | Route | Client purpose |
|---|---|---|
| GET | `/` | Backend health check |
| GET | `/repositories` | List repositories |
| GET | `/dashboard/{repository}` | Dashboard metrics and findings |
| GET | `/architecture/{repository}` | Architecture graph |
| POST | `/import-repository` | Import repository |
| POST | `/ask` | Repository-specific RAG question |
| POST | `/impact-analysis` | Component impact analysis |

The base URL is configurable in Settings. The development default is `http://127.0.0.1:8000/`; Android emulator access may require ADB reverse forwarding. Remote deployment should use HTTPS.

Historical live OpenAPI inspection confirmed the seven routes above and did not find role, team, guardrail, or notification routes. A historical `/ask` request returned HTTP 500; the Android client surfaced the backend error instead of returning invented content. The backend was unreachable during the more recent Guardrails review, so current availability and schemas were not re-verified on 25 November 2026.

## 3. Roles and Permissions

- `AppRole` defines `DEVELOPER` and `ENGINEERING_MANAGER`.
- The selected role is persisted in the existing Settings Preferences DataStore (`app_role`) and is observed through the settings flow.
- Settings permits switching roles without an app restart.
- `AppPermissions` centralizes the declared role-to-permission matrix.
- Guardrail management actions check `MANAGE_GUARDRAILS` in the UI and ViewModel.
- Developers can view guardrails and violations; manager-only policy actions are hidden and rejected by the ViewModel for Developer role.
- The role is an editable local preference. It does not represent login, an account, a team membership, or authenticated backend identity.
- The backend has no inspected role authorization endpoints. Client-side checks are not a security boundary.
- Team role management is not implemented.

## 4. Guardrails

Guardrail policies are persisted locally in Preferences DataStore by `GuardrailStore`. Missing policy data yields the current local defaults for circular dependencies, coupling, and isolated components. The app evaluates policies against the existing dashboard and graph responses; no new backend endpoints were added.

The supported policy types and current evaluation scope are:

1. **Circular dependency prohibition** — searches the directed architecture graph for cycles and produces a dependency path. The current algorithm detects DFS back-edge cycles; it should not be described as exhaustive enumeration of all simple cycles in every graph.
2. **Maximum component coupling** — counts distinct incoming and outgoing graph neighbors for each graph node when graph data is available; dashboard component metrics are the fallback. The policy compares the total connections against a configured non-negative threshold.
3. **Maximum component complexity** — policy configuration is represented, but current API models only expose repository-level average complexity, not reliable component-level complexity. The evaluator does not fabricate component values, so this policy cannot currently produce component violations.
4. **Forbidden dependency** — checks configured directed graph edges using exact component IDs or unambiguous labels rather than substring matching.
5. **Forbidden import** — applies exact component matching only to graph relationship labels `import` and `imports`. Other relationship labels are not treated as imports.
6. **Isolated component detection** — flags returned graph nodes with no incoming or outgoing graph edges.
7. **Architecture boundary violation** — checks a configured pair of components and supports forbidding source-to-target, target-to-source, or both directions. Existing policies without a direction retain the legacy source-to-target behavior. This is a pairwise edge rule, not inferred layer enforcement; the graph schema does not expose architectural layer or boundary metadata.

The policy editor validates required names/descriptions, non-negative thresholds, and exact/unique graph component references when graph data is loaded. Managers can create, edit, enable/disable, and delete local policies. ViewModel permission checks remain in force. Policy and repository-data changes trigger re-evaluation through existing flows and loading paths.

### Guardrail Save issue fixed

The Create Guardrail dialog previously called a ViewModel method that returned success immediately after launching an asynchronous DataStore write. This made the dialog's success/close behavior race persistence, while ViewModel validation failures were not presented inside the dialog.

The current implementation:

- Makes create/edit operations suspend and return `Result<Unit>`.
- Awaits `GuardrailStore.save()` before reporting success.
- Updates the in-memory policy list after the awaited write succeeds.
- Returns clear validation or persistence errors to the dialog.
- Shows saving state, prevents dismissal during the save, and closes only on success.
- Preserves the Engineering Manager permission check and Developer read-only behavior.

DataStore itself was already implemented in `GuardrailStore.kt`; no replacement or in-memory fallback was introduced.

## 5. Notifications

The app has a local Notification Center, notification details, Android notification channels, and a runtime notification permission flow on Android 13+. No server push or real-time backend event delivery is implemented.

The current notification implementation includes:

- Separate Developer and Engineering Manager lists stored in the existing `archlens_notifications` Preferences DataStore.
- Migration of legacy notifications into the Manager feed.
- Role-specific read/unread states and role-scoped mark-read/mark-all-read operations.
- Per-repository active working component selection persisted in Settings DataStore for Developer feed filtering.
- Developer notifications derived from actual guardrail violations and dashboard findings that identify the selected component.
- Manager notifications derived from current critical violations, multiple active violations, multi-component violations, and increases in a persisted local risk snapshot.
- Stable IDs and merge behavior that preserves the original creation timestamp and read state on repeated evaluation.
- A retained notification history limit of 500 per feed.

These are local derivations from data the app has loaded. There is no assignment system, no authenticated team, no push token registration, and no background worker to deliver events when the app is closed.

## 6. Backend and Watchdog Monitoring

### Backend status

- The FastAPI source and dependency manifest are not present in this Android workspace.
- Deployment documentation describes the backend as external and the Ubuntu VM as the current deployment.
- The Android repository only contains the Retrofit client and existing API DTOs.
- No new API endpoints for policies, users, permissions, or notifications are present in the Android Retrofit interface, and earlier OpenAPI inspection did not expose those routes.
- Backend persistence, backend-side access control, and analyzer implementation details cannot be verified from this checkout.

### Watchdog monitoring status

- The owner has started working on Watchdog monitoring.
- No `watchdog` package/code, systemd service, monitoring configuration, Docker/Kubernetes monitoring manifest, Prometheus/Grafana setup, alert rules, or monitoring documentation was found in the inspected `C:\Desktop` project contents.
- As a result, implementation details, metrics, monitored processes, alerting behavior, and verification status are **not established by this workspace**.
- The Kubernetes API probes currently use TCP socket availability because the backend health/readiness route contract was not supplied to the deployment scaffold. TCP liveness does not establish application-level health.
- Monitoring should be recorded as “in progress; source not present in this checkout” until the backend/Watchdog project is added or linked and reviewed.

## 7. Kubernetes and Containerization Preparation

The `deployment/` directory is an opt-in scaffold. It does not replace the existing VM deployment and is explicitly not production-ready.

### Included files and resources

- `deployment/docker/api.Dockerfile` — Python 3.12 slim template, installs `requirements.txt` from the external backend build context, runs Uvicorn using `APP_MODULE` (default `main:app`).
- `deployment/docker/worker.Dockerfile` — template requiring an externally supplied `WORKER_COMMAND`; no worker code/entrypoint is provided here.
- `deployment/kubernetes/base/namespace.yaml` — `archlens` namespace.
- `configmap.yaml` — placeholder ChromaDB and Ollama URLs and API port.
- `api.yaml` — single-replica API Deployment and ClusterIP Service, CPU/memory requests and limits, optional Secret reference, and TCP startup/readiness/liveness probes.
- `chroma.yaml` — ChromaDB Deployment/Service and persistent 10 GiB PVC.
- `ollama.yaml` — opt-in Ollama Deployment (zero replicas by default), Service, and persistent 20 GiB model PVC.
- `ingress.yaml` — NGINX Ingress template for `archlens.local` with a referenced TLS Secret.
- `kustomization.yaml` — Kustomize resource list.
- `deployment/README.md` — Minikube/kind setup and deployment cautions.

### Known deployment gaps

- The API Dockerfile must be built using the actual backend source as its build context. That source and `requirements.txt` are not in this project.
- No Kubernetes worker Deployment, queue, asynchronous job API, or worker entrypoint is supplied.
- ChromaDB and Ollama have PVCs; API/backend state persistence requirements are unknown and not configured here.
- Ingress expects a separately created TLS Secret and an installed ingress controller.
- Secrets are referenced, not committed. Users must create real secrets out-of-band and map actual backend-required keys.
- ConfigMap environment variable names are examples and have not been verified against backend code.
- TCP probes need replacement with application health/readiness probes once actual endpoints are defined.
- Backups, restore testing, authentication, network policies, image scanning, observability, production resource sizing, and deployment hardening remain outstanding.
- Ollama may require substantial resources and potentially GPU scheduling; it is configurable separately.

Historical work reported that the YAML was parsed and structurally checked. Docker and kubectl were unavailable during the earlier preparation, so images were not built and the cluster was not deployed.

## 8. Validation History and Current Verification Boundary

- An earlier `:app:assembleDebug` completed successfully during initial app development.
- After the role-separated notification work, `:app:compileDebugKotlin` completed successfully. That compile preceded the subsequent Guardrails evaluator and Guardrail Save changes.
- The Guardrail Save fix and latest evaluator/UI changes have **not** been built or compiled.
- No emulator or device testing is recorded as completed.
- The user has requested manual builds and testing in Android Studio for recent changes.
- No APK build, install, or Gradle task was run for this report.
- No live FastAPI calls succeeded in the latest Guardrails review; the service was unreachable at that time.

Therefore, historical successful build results must not be interpreted as verification of the latest source tree.

## 9. Important Current Limitations

1. Android role selection is local UX state, not backend authentication or authorization.
2. Team management and backend guardrail/notification APIs are absent.
3. Maximum component complexity is not evaluable until the backend returns per-component complexity values.
4. Architecture boundary enforcement only supports configured directed component pairs; no layer metadata exists.
5. Notification generation depends on loaded dashboard/graph data and is not real-time/background push delivery.
6. The actual Watchdog monitoring implementation cannot be audited from the Android checkout.
7. The Kubernetes deployment is an un-deployed template and not production-ready.
8. Latest Guardrail changes still require compilation and manual Android Studio testing.

## 10. Suggested Next Steps

1. Build and manually test the latest Android source in Android Studio, including Manager create/edit/toggle/delete and Developer read-only behavior.
2. Verify policies persist after app restart and that invalid input/storage errors remain visible in the dialog.
3. Exercise all graph-based guardrails against actual sample repositories, including exact component matching and both boundary directions.
4. Add per-component complexity to an existing backend response before implementing complexity violations.
5. Add or link the backend and Watchdog source so monitoring can be documented and reviewed from evidence.
6. For Watchdog, document monitored services, metrics/check intervals, restart policy, logs, alerts, and failure recovery; verify monitoring survives VM restart.
7. Keep VM deployment unchanged until containerization requirements and parity are tested.
8. Before Kubernetes production use, implement health endpoints, worker/queue architecture if required, persistent backend state, authentication, secret management, network controls, backups/restore, observability, and security reviews.

## 11. Key File Reference

### Android app

- `app/src/main/java/com/archlens/app/presentation/ArchLensRoot.kt` — app theme, navigation, top-level notification badge and screen wiring.
- `app/src/main/java/com/archlens/app/presentation/ArchLensViewModel.kt` — backend workflow orchestration, role-aware local policy actions, notification derivation and guardrail persistence path.
- `app/src/main/java/com/archlens/app/presentation/screens/ArchLensScreens.kt` — dashboard, repository, graph, findings, assistant, impact, settings and active-component UI.
- `app/src/main/java/com/archlens/app/presentation/screens/SecurityScreens.kt` — guardrail management/editor, Notification Center and notification detail UI.
- `app/src/main/java/com/archlens/app/presentation/ArchLensApiState.kt` — observable UI request and security-feature state.
- `app/src/main/java/com/archlens/app/domain/model/AppSettings.kt` — theme, local roles, permissions and active-component preferences model.
- `app/src/main/java/com/archlens/app/domain/model/SecurityModels.kt` — guardrail policies/violations, notification types and boundary directions.
- `app/src/main/java/com/archlens/app/domain/service/GuardrailEvaluator.kt` — local policy evaluation against backend DTOs.
- `app/src/main/java/com/archlens/app/data/local/SettingsStore.kt` — preferences for role, theme, backend URL and active component.
- `app/src/main/java/com/archlens/app/data/local/GuardrailStore.kt` — local policy persistence and defaults.
- `app/src/main/java/com/archlens/app/data/local/NotificationStore.kt` — role-specific notification feeds, migration, read state and local risk snapshots.
- `app/src/main/java/com/archlens/app/data/notification/ArchLensNotificationPoster.kt` — local Android notification posting.
- `app/src/main/java/com/archlens/app/data/remote/ApiService.kt` — Retrofit API contract.
- `app/src/main/java/com/archlens/app/data/remote/dto/ApiModels.kt` — backend response DTOs, including current dashboard and graph fields.
- `app/src/main/java/com/archlens/app/data/ArchLensRepositoryImpl.kt` — backend calls and error conversion.
- `app/src/main/java/com/archlens/app/domain/repository/ArchLensRepository.kt` — domain repository interface.
- `app/src/main/java/com/archlens/app/di/AppModule.kt` — Hilt, Retrofit, Gson and OkHttp configuration.
- `app/src/main/java/com/archlens/app/MainActivity.kt` and `app/src/main/AndroidManifest.xml` — activity, notification channels and Android permissions.

### Deployment

- `deployment/README.md`
- `deployment/docker/api.Dockerfile`
- `deployment/docker/worker.Dockerfile`
- `deployment/kubernetes/base/namespace.yaml`
- `deployment/kubernetes/base/configmap.yaml`
- `deployment/kubernetes/base/api.yaml`
- `deployment/kubernetes/base/chroma.yaml`
- `deployment/kubernetes/base/ollama.yaml`
- `deployment/kubernetes/base/ingress.yaml`
- `deployment/kubernetes/base/kustomization.yaml`

