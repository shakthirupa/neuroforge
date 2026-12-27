# Milestone 4 deployment guide

## What is included

The project includes the Angular UI, Spring Boot API, PostgreSQL persistence, Keycloak authentication, release approvals, blue/green slot management, rollback validation, alerts, audit and event history, live SSE, optional Kafka and Redis, Prometheus and Grafana, and GitHub Actions and Jenkins pipelines.

The default Compose setup is for local development. Production Kubernetes deployment requires a working cluster, registry, identity provider, database and configured CI credentials. The application targets one shared blue/green service. Do not use the same slots for unrelated applications.

## Run locally with Compose

Install Java 25, Maven 3.9+, Node.js 22.12+ or 24, npm and Docker Desktop. Open PowerShell in the folder containing docker-compose.yml.

```powershell
docker compose up -d
cd backend
mvn spring-boot:run
```

In another terminal, from the project root

```powershell
cd frontend
npm ci
npm start
```

Open http://localhost:4200. The local development administrator is admin@neuroforge.com with password Admin@123. Keycloak is at http://localhost:8180, Prometheus at http://localhost:9090 and Grafana at http://localhost:3000. The API listens on 8081. Wait for Keycloak and PostgreSQL to become ready before signing in.

The local Compose database is exposed on 127.0.0.1:5434 to coexist with Windows PostgreSQL on port 5432. The local API uses port 5434 by default. Container-to-container connections still use port 5432. To override the local API connection, set DB_URL before starting Maven.

Use docker compose logs -f to inspect infrastructure. Stop with docker compose down. Avoid -v unless you intend to delete the local database and monitoring data.

## Local Kubernetes blue/green

Enable Kubernetes in Docker Desktop, or create a local kind or minikube cluster. Docker must be able to pull the required images. Check the context and nodes first

```powershell
kubectl config get-contexts
kubectl --context docker-desktop get nodes
```

Stop the Compose stack and local API/UI processes to free the forwarded ports. From the project root run the fresh-install script with the actual local context name

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\Deploy-LocalKubernetes.ps1 -Context docker-desktop -Build
```

For kind use its kind-* context and install the kind CLI. For minikube use the minikube context and CLI. The script refuses to overwrite an existing neuroforge namespace. It builds the API and UI images, creates local development infrastructure, initializes the worker and traffic slots, and installs monitoring. It requires a default StorageClass for PostgreSQL. If an installation fails, inspect kubectl -n neuroforge get pods and kubectl -n neuroforge describe pod before deciding how to recover. Do not delete the namespace if it contains data you need.

Run each port-forward in a separate terminal

```powershell
kubectl --context docker-desktop -n neuroforge port-forward service/nexus-ui 4200:4200
kubectl --context docker-desktop -n neuroforge port-forward service/keycloak 8180:8180
kubectl --context docker-desktop -n neuroforge port-forward service/prometheus 9090:9090
kubectl --context docker-desktop -n neuroforge port-forward service/grafana 3000:3000
```

Open http://localhost:4200 and sign in. Check pods, service selection and readiness with

```powershell
kubectl --context docker-desktop -n neuroforge get pods,services
kubectl --context docker-desktop -n neuroforge get service nexus -o yaml
```

The local registry tags must exist in the cluster image store before a release can be deployed. The fresh-install script uses local for the initial image. Subsequent versions must be built and loaded or pushed to a registry accessible to the cluster. Record a successful pipeline run with the exact artifact version before deploying it. Release and rollback actions switch the backend service selector when Kubernetes is enabled. The worker remains on its separately managed image.

## CI and external integrations

Configure the Nexus backend with GITHUB_REPO as owner/repo, GITHUB_TOKEN with read access to Actions, and a strong INTEGRATION_TOKEN. Configure JENKINS_URL, JENKINS_JOB, JENKINS_USER and JENKINS_TOKEN for live Jenkins checks. Set SONAR_URL, SONAR_TOKEN and SONAR_PROJECT_KEY for live SonarQube checks. Set REQUIRE_QUALITY_GATE=true to block accepted CI runs when the quality gate cannot be verified or has failed.

The GitHub workflow uses repository secrets DOCKERHUB_USERNAME, DOCKERHUB_TOKEN, WEBHOOK_URL, INTEGRATION_TOKEN and NEXUS_PIPELINE_ID. WEBHOOK_URL is the externally reachable API origin, without /api. The webhook token must match the backend. For Sonar analysis set ENABLE_SONAR=true and SONAR_PROJECT_KEY as repository variables, and SONAR_HOST_URL and SONAR_TOKEN as secrets.

For automated deployment set ENABLE_NEXUS_CD=true and KEYCLOAK_ISSUER as repository variables. Configure NEXUS_API_URL and NEXUS_API_TOKEN as secrets. The API token must have permission to create and deploy releases and must be refreshed when it expires. Protect the GitHub production environment with required reviewers. The workflow tags both images with the GitHub run number. Configure the backend image repository to match the published backend image. The frontend issuer is baked into the UI image at build time.

The Jenkinsfile requires configured Java 25, Maven and Node 24 tools. Configure NEXUS_WEBHOOK_URL, NEXUS_PIPELINE_ID and the NEUROFORGE_WEBHOOK_TOKEN credential. Optional publishing and deployment use the credentials and environment variables referenced in that file. CI webhook requests use X-Integration-Token. Webhook endpoints are /api/ops/integrations/github-actions and /api/ops/integrations/jenkins.

## Production preparation

Edit deploy/kubernetes/nexus.yaml for your actual registry, database, identity URLs and allowed origins. Create the nexus-secrets secret through your secret manager. Supply DB_USERNAME, DB_PASSWORD, KEYCLOAK_ADMIN_PASSWORD and the integration credentials as needed. Enable REQUIRE_QUALITY_GATE when Sonar is configured. Configure TLS ingress, restricted network access, image pull credentials, backups, resource limits and monitoring. Deploy the UI behind an ingress or adapt the local frontend manifest for your environment.

Configure Keycloak authorization code flow with PKCE S256, exact production redirect URIs and web origins. Disable direct access grants for production. The realm must provide the roles claim expected by the API and UI. Configure token audience validation for your deployment. The bundled realm contains development accounts and must not be used unchanged in production.

Apply deploy/postgresql/audit-immutability.sql as a database administrator after the application creates its tables. Use restricted database roles. The default Hibernate schema update setting is for development and should be replaced with controlled migrations in production.

The Kubernetes deployer checks the target image and readiness before switching the service and checks it again afterward. If a switch fails, inspect the live service selector and deployment images before retrying. Database transactions cannot atomically roll back Kubernetes changes. Reconcile the recorded slots with the cluster after a partial failure or manual recovery.

## Verification and limits

Run mvn test from backend and npm test -- --watch=false followed by npm run build from frontend. Backend tests use an isolated H2 database. A local PostgreSQL and Keycloak preview was also exercised, including a live SSE event. Full Kubernetes, Kafka, Redis, external CI and Sonar integration verification requires the corresponding live services. No production deployment or external repository push is performed by packaging this project.

Revoke any previously exposed GitHub token in GitHub settings. Removing a token from source files does not invalidate it or remove it from old Git commits. Store replacement credentials in environment variables or a secret manager.
