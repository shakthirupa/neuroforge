# NeuroForge Nexus

For local Kubernetes deployment, CI integration and verification limits, see [DEPLOYMENT.md](DEPLOYMENT.md). See [PROGRESS.md](PROGRESS.md) for verification results.

NeuroForge Nexus is a software lifecycle and DevOps workspace covering Milestones 1â€“4. It includes an Angular interface, a Spring Boot API and local infrastructure for identity, persistence and observability.

## Milestone coverage

| Area | Features |
| --- | --- |
| Identity and projects | Keycloak sign-in, role-based access, users, projects and membership |
| Agile delivery | Kanban tasks, sprints, story points, velocity and burndown |
| CI/CD | Pipelines, runs and stages, GitHub Actions and Jenkins webhooks, build and deployment tracking |
| Release management | Release creation, independent approval for critical releases, blue/green slots, deployment history and validated rollback |
| Quality and lifecycle | Requirements, test cases and test executions linked to projects |
| Operations | Service health, JVM and OS metrics, alerts, event and audit history, unified log search, integrations and reports |
| Platform | Prometheus and Grafana provisioning, optional Redis, Kafka outbox and ELK, domain routing and Kubernetes deployment manifests |

## Local setup

Install Java 25, Maven 3.9+, Node.js 22.12+ or a compatible newer LTS release, npm and Docker Compose. The backend uses Spring Boot 4 and the frontend uses Angular 20.

From the project root, start the infrastructure.

```sh
docker compose up -d
```

Wait for Keycloak to import the realm. Start the API and UI in separate terminals.

```sh
cd backend
mvn spring-boot:run
```

```sh
cd frontend
npm ci
npm start
```

Open [the UI](http://localhost:4200). The API is at [port 8081](http://localhost:8081/api), Keycloak at [port 8180](http://localhost:8180), Prometheus at [port 9090](http://localhost:9090) and Grafana at [port 3000](http://localhost:3000).

The development administrator is `admin@neuroforge.com` with password `Admin@123`. Local credentials are for development only. Change all defaults and use TLS before exposing services. Local development uses the password grant. The production UI uses authorization code with PKCE. Configure the production Keycloak client and disable direct grants as described in DEPLOYMENT.md.

To run the backend in Docker, stop the local API and run `docker compose --profile app up -d --build`. The UI can still run locally. Use `docker compose down` to stop the stack. Adding `-v` deletes persisted local data.

## Optional platform services

The platform overlay adds Redis, a single-node Kafka broker and Elasticsearch, Logstash and Kibana. These development services use local-only security settings and need additional hardening for shared environments.

```sh
docker compose -f docker-compose.yml -f compose.platform.yml --profile platform up -d
```

For a locally running API, set `KAFKA_ENABLED=true`, `KAFKA_BOOTSTRAP_SERVERS=localhost:19092`, `REDIS_ENABLED=true`, `REDIS_HOST=localhost`, `SPRING_PROFILES_ACTIVE=local,elk` and `LOGSTASH_DESTINATION=localhost:5000`. In PowerShell use `$env:NAME="value"` before starting Maven. Kibana is at [port 5601](http://localhost:5601).

To run the API with the platform in Docker, set `KAFKA_ENABLED=true`, `REDIS_ENABLED=true` and `SPRING_PROFILES_ACTIVE=local,elk` in the shell, then run

```sh
docker compose -f docker-compose.yml -f compose.platform.yml --profile platform --profile app up -d --build
```

The Kafka outbox publishes persisted events with at-least-once delivery. Consumers should deduplicate by event ID. Redis is optional and used for report caching. ELK receives structured logs when the `elk` profile is active.

## Domain services

An optional Compose overlay runs user, project, sprint, CI/CD, operations and reporting domains behind an nginx gateway.

```sh
docker compose -f docker-compose.yml -f compose.services.yml --profile microservices up -d --build
```

The gateway listens on port 8081. Domain instances use the same application artifact and shared PostgreSQL database. The operations and CI/CD instances own scheduled jobs. Add the platform overlay and profile when the optional services are needed. Stop the monolithic API before starting the gateway.

## Releases and deployment

Create a pipeline and record a successful build before deploying a release. Critical releases require approval by another authorized user. Rollback targets must have a successful deployment in the selected environment. The two slots are shared platform-wide.

By default, slot changes record state in PostgreSQL. To perform real Kubernetes rollouts, configure the manifests in `deploy/kubernetes/nexus.yaml` for your cluster. Replace image names, registry, database and identity URLs. Create the `neuroforge` namespace and a `nexus-secrets` secret containing database credentials and any integration credentials. Apply the manifests with `kubectl apply -f deploy/kubernetes/nexus.yaml`. The service account can read and patch the two deployments and the service in that namespace.

The optional Kubernetes deployer updates the inactive deployment image, waits for rollout readiness and switches the service selector. Configure the image repository to match the pipeline version tags. The manifest targets one shared application, so enable this only for pipelines that deploy that application. Configure ingress, TLS, image pull credentials, network policies and production secrets separately. The worker runs scheduled jobs independently of the traffic slots. After a manual recovery using `scripts/promote.sh` or `scripts/rollback.sh`, reconcile the database slot state with the cluster before resuming automated deployments.

Docker rollback runs only an administrator-configured command when `DOCKER_ROLLBACK_COMMAND` is set. Review and restrict that command and its execution environment.

## CI integrations

The GitHub Actions workflow builds and tests both applications. Configure the repository secrets `WEBHOOK_URL` and `INTEGRATION_TOKEN`, and the secret `NEXUS_PIPELINE_ID` to record runs in Nexus. The webhook URL must be reachable from the runner. Docker publishing requires the configured Docker Hub secrets.

For optional automated deployment, set `ENABLE_NEXUS_CD=true` and configure `NEXUS_API_URL`, `NEXUS_API_TOKEN` and `NEXUS_PIPELINE_ID`. Protect the GitHub production environment with required reviewers. The token must have the roles needed for release creation and deployment. The workflow uses the run number as the release version. Configure the Kubernetes deployer before relying on actual traffic switching.

Jenkins requires the JDK, Maven and Node.js tools named in `Jenkinsfile`. Configure `NEXUS_WEBHOOK_URL`, `NEXUS_PIPELINE_ID` and the `NEUROFORGE_WEBHOOK_TOKEN` credential. Optional analysis and image publishing require the credentials referenced in the pipeline.

Webhook endpoints are `POST /api/ops/integrations/github-actions` and `POST /api/ops/integrations/jenkins`. Send `X-Integration-Token` matching `INTEGRATION_TOKEN`. Payloads support branch, version, status, pipeline ID and provider run details.

## Configuration and security

| Variables | Purpose |
| --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL connection |
| `KEYCLOAK_ISSUER`, `KEYCLOAK_JWK_URI`, `KEYCLOAK_SERVER_URL` | Identity and token validation |
| `CORS_ORIGINS` | Allowed UI origins |
| `GITHUB_TOKEN`, `GITHUB_REPO`, `INTEGRATION_TOKEN` | CI integrations and webhook authentication |
| `SONAR_URL`, `SONAR_TOKEN`, `SONAR_PROJECT_KEY` | SonarQube integration |
| `KAFKA_ENABLED`, `KAFKA_BOOTSTRAP_SERVERS` | Optional event publishing |
| `REDIS_ENABLED`, `REDIS_HOST` | Optional report cache |
| `KUBERNETES_ENABLED`, `KUBERNETES_NAMESPACE`, `KUBERNETES_IMAGE_REPOSITORY` | Kubernetes rollout integration |

Keep secrets in environment variables or a secret store. If the GitHub token mentioned in the original snapshot was real, revoke it in GitHub. Removing it from a file does not invalidate it or remove it from prior Git commits. This archive excludes Git history.

The audit API is append-only. For database-level protection, apply `deploy/postgresql/audit-immutability.sql` after the application has created its tables, using a database administrator account. Use restricted database roles and backups in production.

## Monitoring

Prometheus scrapes Actuator metrics and Grafana provisions the dashboard. Health samples support observed uptime over the available 24-hour window. MTTR is calculated from resolved critical alerts. The 99.99% uptime and 12-minute MTTR values are targets, not guarantees. Missing samples and deployment topology affect interpretation. In a domain deployment, process metrics describe each instance and Prometheus scrapes the individual services.

## Verification

```sh
cd backend
mvn test
```

```sh
cd frontend
npm ci
npm test -- --watch=false
npm run build
```

Backend tests use an isolated test database. Live Keycloak, PostgreSQL, Kafka, CI providers and Kubernetes require environment-specific integration verification.
