# NeuroForge Nexus — Milestone 1

Enterprise Software Lifecycle & DevOps Management System.

## Prerequisites

- Docker & Docker Compose
- Java 21+
- Node.js 20+ / npm 10+
- Maven 3.9+

## Quick Start

### 1. Start infrastructure (PostgreSQL + Keycloak)

```bash
docker-compose up -d
```

Wait ~30 seconds for Keycloak to finish importing the realm. Verify at http://localhost:8180.

### 2. Start the backend

```bash
cd backend
mvn spring-boot:run
```

Backend runs on http://localhost:8080.

### 3. Start the frontend

```bash
cd frontend
npm install
npm start
```

Frontend runs on http://localhost:4200.

---

## Default Credentials

| User | Email | Password | Role |
|------|-------|----------|------|
| System Admin | admin@neuroforge.com | Admin@123 | ADMIN |

Register additional users via http://localhost:4200/register — they receive the DEVELOPER role by default. An admin can promote them via User Management.

---

## Architecture

```
frontend/   Angular 20 SPA (angular-oauth2-oidc, PKCE flow)
backend/    Spring Boot 3 REST API (OAuth2 resource server, JWT)
keycloak/   Realm import JSON (roles, clients, default admin user)
```

### Authentication Flow

1. User clicks "Sign in" → redirected to Keycloak login page (PKCE).
2. Keycloak issues JWT with `roles` claim.
3. Angular stores token via `angular-oauth2-oidc`; `AuthInterceptor` attaches `Authorization: Bearer` to every API call.
4. Spring Security validates JWT against Keycloak's JWKS endpoint and extracts `ROLE_*` authorities.

---

## API Endpoints

### Auth
| Method | Path | Access |
|--------|------|--------|
| POST | /api/auth/register | Public |

### Users (Admin only)
| Method | Path | Description |
|--------|------|-------------|
| GET | /api/users | List / search users |
| GET | /api/users/{id} | Get user |
| PUT | /api/users/{id}/role | Change role |
| PATCH | /api/users/{id}/status | Activate / deactivate |

### Projects
| Method | Path | Access |
|--------|------|--------|
| POST | /api/projects | ADMIN, PROJECT_MANAGER |
| GET | /api/projects | Authenticated (filtered by membership for non-privileged) |
| GET | /api/projects/{id} | Members + privileged |
| PUT | /api/projects/{id} | ADMIN, PROJECT_MANAGER |
| DELETE | /api/projects/{id} | ADMIN only |
| GET | /api/projects/{id}/members | Members + privileged |
| POST | /api/projects/{id}/members | ADMIN, PROJECT_MANAGER |
| DELETE | /api/projects/{id}/members/{userId} | ADMIN, PROJECT_MANAGER |

### Dashboard
| Method | Path | Access |
|--------|------|--------|
| GET | /api/dashboard/summary | Authenticated |
| GET | /api/dashboard/project-status | Authenticated |
| GET | /api/dashboard/user-distribution | Authenticated |

---

## Running Tests

```bash
cd backend
mvn test
```

Tests use H2 in-memory database (PostgreSQL-compatible mode). Keycloak calls are mocked via Mockito.

---

## Environment Variables (backend)

| Variable | Default | Description |
|----------|---------|-------------|
| DB_URL | jdbc:postgresql://localhost:5432/neuroforge | PostgreSQL JDBC URL |
| DB_USERNAME | neuroforge | DB user |
| DB_PASSWORD | neuroforge123 | DB password |
| KEYCLOAK_ISSUER | http://localhost:8180/realms/neuroforge | JWT issuer |
| KEYCLOAK_JWK_URI | http://localhost:8180/realms/neuroforge/protocol/openid-connect/certs | JWKS URI |
| KEYCLOAK_SERVER_URL | http://localhost:8180 | Keycloak admin base URL |
| KEYCLOAK_REALM | neuroforge | Realm name |
| KEYCLOAK_ADMIN_USERNAME | admin | Keycloak master admin username |
| KEYCLOAK_ADMIN_PASSWORD | admin123 | Keycloak master admin password |
| CORS_ORIGINS | http://localhost:4200 | Allowed CORS origins |

---

## Roles & Permissions

| Role | Projects | Users | Dashboard |
|------|----------|-------|-----------|
| ADMIN | Full CRUD | Full management | All stats |
| PROJECT_MANAGER | Create, read, update; manage members | — | Project stats |
| DEVELOPER | View assigned only | — | Project stats |
| TESTER | View assigned only | — | Project stats |
| DEVOPS_ENGINEER | View assigned only | — | Project stats |

---

## Milestone 2 (not yet implemented)

Sprint & task management, Kanban boards, story points, velocity and burndown charts.
