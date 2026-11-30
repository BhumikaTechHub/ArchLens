# ArchLens deployment scaffold

This directory is an opt-in Kubernetes starting point. The Ubuntu VM remains
the current backend deployment. This Windows Android project does not contain
the FastAPI application, worker source, its dependency lockfile, or a backend
OpenAPI export, so the API image recipe and cluster configuration must be
adapted and built from the actual backend checkout before deployment.

## Local cluster

Use Minikube or kind with a Kubernetes version that supports
`networking.k8s.io/v1` Ingress and Kustomize. Install an NGINX ingress
controller separately. ChromaDB has persistent storage; Ollama is a separately
configurable, opt-in deployment (`replicas: 0` by default) with its own model
PVC. Ollama may need GPU scheduling and considerably more memory for the
selected model.

1. Build the API image using the **backend repository** as the build context.
   The recipe expects `requirements.txt` in that context and defaults to
   `main:app`; set `APP_MODULE` if the backend exposes the ASGI app elsewhere.
   Review that repository's `.dockerignore` to exclude credentials, local
   databases, model files, and version-control data.
2. Load or push the image to the local cluster registry. For Minikube, for
   example:

   ```powershell
   docker build -f C:\Desktop\ArchLens-Android\deployment\docker\api.Dockerfile `
     -t archlens-api:dev C:\path\to\backend
   minikube image load archlens-api:dev
   ```

3. Review `base/configmap.yaml` and map its ChromaDB/Ollama URL keys to the
   environment-variable names the real backend supports. The values in this
   scaffold are deployment placeholders, not an inspected backend contract.
4. Create credentials out of band only if the backend needs them; do not commit
   Secret manifests or put secret values in ConfigMaps, Docker build args, or
   images. The API Deployment optionally imports a Secret named
   `archlens-backend`:

   ```powershell
   kubectl create namespace archlens
   kubectl -n archlens create secret generic archlens-backend `
     --from-env-file=C:\secure\archlens-backend.env
   ```

   Replace the example key name with the backend's actual required keys. Supply
   the environment file from a secure local secret manager; never commit it.
5. Apply the manifests:

   ```powershell
   kubectl apply -k C:\Desktop\ArchLens-Android\deployment\kubernetes\base
   ```

   The namespace resource is included; the secret must be created after the
   namespace exists. Inspect pod PVC binding, pod events, and logs before
   routing traffic. Install the ingress controller and map `archlens.local` to
   the cluster ingress address in the local hosts file. Create the referenced
   TLS secret using a certificate for that hostname before enabling HTTPS:

   ```powershell
   kubectl -n archlens create secret tls archlens-tls `
     --cert=C:\path\to\tls.crt --key=C:\path\to\tls.key
   ```

   For a local-only HTTP setup, remove the `tls` section from the Ingress
   manifest and do not send credentials or source code over that connection.
6. To opt in to Ollama, scale its deployment to one replica and select/pull an
   inference model through the Ollama service. Configure the backend for that
   model and service using the backend's supported settings.

The API probes deliberately check TCP listener availability because no API
health/readiness routes have been provided. Replace them with application
health checks once the backend contract is known. There is no worker
Deployment: no asynchronous job API, queue, or worker entrypoint is present in
the supplied project. `docker/worker.Dockerfile` is only a build recipe for a
future backend worker context that exposes its command via `WORKER_COMMAND`.

ChromaDB's and Ollama's PVCs need a cluster StorageClass that supports
`ReadWriteOnce`. Configure backups, restore tests, authentication, TLS,
NetworkPolicies, image scanning, observability, and resource sizing before
production use. This scaffold is **not production-ready**.
