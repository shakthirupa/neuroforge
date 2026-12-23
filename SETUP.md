# NeuroForge Nexus — Setup Guide

## First Time / Reset (run this if login gives 401)

```bat
reset-keycloak.bat
```

This wipes only the Keycloak database volume and re-imports the realm fresh.
Your app data (PostgreSQL) is NOT touched.

---

## Normal Start

```bash
# 1. Start infrastructure
docker-compose up -d

# 2. Wait ~30s for Keycloak, then start backend
cd backend
mvn spring-boot:run

# 3. Start frontend
cd frontend
npm install
npm start
```

---

## Default Credentials

| User         | Email                  | Password   | Role  |
|--------------|------------------------|------------|-------|
| System Admin | admin@neuroforge.com   | Admin@123  | ADMIN |

Register new users at http://localhost:4200/register

---

## Troubleshooting

### 401 on login
Keycloak's `neuroforge-app` client needs `directAccessGrantsEnabled: true`.

**Fix:** Run `reset-keycloak.bat` to wipe Keycloak DB and re-import the realm.

Or manually in Keycloak Admin (http://localhost:8180):
1. Login with admin / admin123
2. Select realm `neuroforge`
3. Clients → neuroforge-app → Settings
4. Enable "Direct access grants"
5. Save

### "Cannot reach authentication server"
Keycloak is not running. Run: `docker-compose up -d`

### Name shows wrong after login
Run `reset-keycloak.bat` to clear seeded mock users from Keycloak.
Then restart the backend once to trigger `MockDataCleaner`.

---

## Architecture

```
frontend/   Angular 20 SPA
backend/    Spring Boot 3 REST API (OAuth2 resource server)
keycloak/   Realm import JSON
```

### Auth Flow
1. User submits email + password on login page
2. Frontend calls Keycloak token endpoint (grant_type=password)
3. Keycloak returns JWT with `roles` and `name` claims
4. Frontend stores token in localStorage
5. AuthInterceptor attaches `Authorization: Bearer <token>` to every API call
6. Frontend calls `/api/auth/sync` → backend creates/updates local UserProfile
7. Spring Security validates JWT against Keycloak JWKS endpoint

---

## Roles

| Role             | Register | Projects | Tasks | Users |
|------------------|----------|----------|-------|-------|
| ADMIN            | Seeded   | Full CRUD | All  | Full  |
| PROJECT_MANAGER  | /register | Create/Update | All | — |
| DEVELOPER        | /register | View assigned | Own | — |
| TESTER           | /register | View assigned | Own | — |
| DEVOPS_ENGINEER  | /register | View assigned | Own | — |
| SCRUM_MASTER     | /register | View assigned | Own | — |
| TECH_LEAD        | /register | View assigned | Own | — |
| BUSINESS_ANALYST | /register | View assigned | Own | — |
