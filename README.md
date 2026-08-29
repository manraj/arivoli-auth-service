# Arivoli Auth Service

Central authentication service for Arivoli Academy and future personal products.

| | |
|---|---|
| **Port** | `8082` |
| **Context path** | `/api/auth` |
| **Health** | `GET /api/auth/actuator/health` |
| **Swagger (local/h2)** | `http://localhost:8082/api/auth/swagger-ui.html` |

## Purpose

This service owns **authentication and identity** only:

- User signup and signin
- JWT access token issuing
- Refresh token lifecycle (issue, rotate, revoke)
- Logout
- Role and permission mapping
- First super admin bootstrap

It does **not** store detailed user profiles or business-specific user data. That belongs in **arivoli-user-service**.

## Tech stack

- Java 21, Spring Boot 3.4
- PostgreSQL + Flyway (H2 in-memory for zero-setup dev)
- Spring Data JPA, Lombok, MapStruct, Maan frameworks

## API endpoints

Base URL (local): **http://localhost:8082/api/auth**

| Method | Path | Access |
|--------|------|--------|
| POST | `/v1/signup` | Public |
| POST | `/v1/signin` | Public |
| POST | `/v1/refresh` | Public |
| POST | `/v1/logout` | Protected |
| GET | `/v1/me` | Protected |
| GET | `/v1/setup-required` | Public |
| POST | `/v1/setup-superadmin` | Public (only when no users exist) |

---

## Local development

### Prerequisites

- Java 21
- Optional: Docker (for shared PostgreSQL via orchestration repo)

### Profiles

| Profile | Database | When to use |
|---------|----------|-------------|
| **`h2`** (default) | In-memory H2 (PostgreSQL mode) | Quick smoke tests — no DB install |
| **`local`** | PostgreSQL on `localhost:5432` | Full local stack with user/ecommerce/orchestration |
| **`docker`** | PostgreSQL in Docker network | Container / Compose runs |
| **`gcp`** | Cloud SQL PostgreSQL | Cloud Run |

### Option A — H2 (fastest)

No database setup. Gradle loads `env/env.h2.dev` automatically.

```bash
./gradlew bootRun
```

Windows: `gradlew.bat bootRun`

Verify:

```bash
curl http://localhost:8082/api/auth/actuator/health
curl http://localhost:8082/api/auth/v1/setup-required
```

### Option B — PostgreSQL (recommended for integration)

**1. Start shared Postgres** (creates `arivoli_auth_db`, `arivoli_user_db`, `arivoli_ecommerce_db`):

```bash
cd ../arivoli-orchestration-service
docker compose -f docker-compose.postgres.yml up -d
```

**2. Configure env** (one time):

```bash
cp env/env.local.example env/env.local.dev
```

Set in `env/env.local.dev`:

```properties
SPRING_PROFILES_ACTIVE=local
DB_HOST=localhost
DB_PORT=5432
DB_NAME=arivoli_auth_db
DB_USERNAME=postgres
DB_PASSWORD=postgres
AUTH_JWT_SECRET=<same-secret-used-by-user-orchestration-ecommerce>
```

**3. Run:**

```bash
./gradlew bootRun
```

Gradle loads `env/env.h2.dev` first, then `env/env.local.dev` (later values override).

### Full local stack startup order

When running all backends + orchestration on the host:

| Step | Service | Port | Command |
|------|---------|------|---------|
| 1 | PostgreSQL | 5432 | `docker compose -f docker-compose.postgres.yml up -d` (orchestration repo) |
| 2 | **Auth** (this) | 8082 | `./gradlew bootRun` |
| 3 | User | 8083 | `./gradlew bootRun` |
| 4 | Ecommerce | 8084 | `./gradlew bootRun` |
| 5 | Orchestration | 8500 | `./gradlew bootRun` |
| 6 | UI (optional) | 5173 | `npm run dev` in `sri-raja-super-mart-ui` |

Use the **same** JWT secret everywhere: `AUTH_JWT_SECRET` here; `JWT_SECRET` in user, ecommerce, and orchestration.

---

## Environment configuration

| Variable | Description | Default |
|----------|-------------|---------|
| `SPRING_PROFILES_ACTIVE` | Active profile | `h2` |
| `PORT` | Server port | `8082` |
| `DB_HOST` | PostgreSQL host | `localhost` |
| `DB_PORT` | PostgreSQL port | `5432` |
| `DB_NAME` | Database name | `arivoli_auth_db` |
| `DB_USERNAME` | DB user | `postgres` (local) |
| `DB_PASSWORD` | DB password | per environment |
| `AUTH_JWT_SECRET` | HMAC JWT signing secret | required |
| `AUTH_JWT_ACCESS_TOKEN_MINUTES` | Access token TTL | `120` (2 hours) |
| `AUTH_JWT_REFRESH_TOKEN_DAYS` | Refresh token TTL | `7` |
| `APP_CORS_ALLOWED_ORIGINS` | CORS origins | profile-specific |
| `ARIVOLI_SECRETS_FILE` | Optional machine-global secrets path | — |

Committed templates: `env/env.h2.dev`, `env/env.local.example`, `env/env.docker.example`, `env/env.gcp.example`  
Gitignored dev files: `env/env.local.dev`, `env/env.docker.dev`, `env/env.gcp.*.yaml`

---

## Docker

**Single container** (Postgres on host):

```bash
docker build -t arivoli-auth-service .
cp env/env.docker.example env/env.docker.dev
docker run --rm --env-file env/env.docker.dev -p 8082:8082 \
  --add-host=host.docker.internal:host-gateway arivoli-auth-service
```

**Full stack** (Postgres + auth + user + orchestration):

```bash
cd ../arivoli-orchestration-service
cp env/env.docker.example env/env.docker.dev
cp ../arivoli-auth-service/env/env.docker.example ../arivoli-auth-service/env/env.docker.dev
cp ../arivoli-user-service/env/env.docker.example ../arivoli-user-service/env/env.docker.dev
docker compose up --build
```

Compose sets `DB_HOST=postgres` for auth/user automatically.

---

## Build & test

```bash
./gradlew clean build
```

Tests use in-memory H2 (PostgreSQL mode) with Flyway — no external DB required.

---

## Deployment

### GCP Cloud Run (summary)

Full runbook: **[deploy/GCP.md](deploy/GCP.md)**

| Item | Value |
|------|-------|
| Port | `8082` |
| Profile | `gcp` |
| Database | Cloud SQL PostgreSQL — `arivoli_auth_db` |
| Image | `asia-south1-docker.pkg.dev/arivoli-academy/arivoli-services/arivoli-auth-service` |
| Secrets | `DB_PASSWORD=academy-db-password:latest`, `AUTH_JWT_SECRET=arivoli-jwt-secret:latest` |
| Env file | `env/env.gcp.<stage>.yaml` (no passwords in git) |

**Quick deploy:**

```bash
gcloud auth configure-docker asia-south1-docker.pkg.dev

docker build -t asia-south1-docker.pkg.dev/arivoli-academy/arivoli-services/arivoli-auth-service:latest .
docker push asia-south1-docker.pkg.dev/arivoli-academy/arivoli-services/arivoli-auth-service:latest

gcloud run deploy arivoli-auth-service \
  --project=arivoli-academy \
  --region=asia-south1 \
  --image=asia-south1-docker.pkg.dev/arivoli-academy/arivoli-services/arivoli-auth-service:latest \
  --add-cloudsql-instances=arivoli-academy:asia-south1:arivoli-postgres-prod \
  --env-vars-file=env/env.gcp.prod.yaml \
  --set-secrets=DB_PASSWORD=academy-db-password:latest,AUTH_JWT_SECRET=arivoli-jwt-secret:latest \
  --allow-unauthenticated \
  --port=8082
```

Capture the service URL for orchestration:

```bash
gcloud run services describe arivoli-auth-service \
  --project=arivoli-academy --region=asia-south1 --format='value(status.url)'
```

### Recommended cloud deploy order

Deploy domain services **before** orchestration:

1. **Auth** (this service)
2. User
3. Ecommerce
4. Orchestration — set `AUTH_SERVICE_URL`, `USER_SERVICE_URL`, `ECOMMERCE_SERVICE_URL` to Cloud Run HTTPS origins

### Other clouds

| Profile | Database |
|---------|----------|
| `aws` | AWS RDS PostgreSQL — set `DB_HOST`, `DB_PORT`, credentials |
| `azure` | Azure Database for PostgreSQL — SSL via `sslmode=require` |

---

## License

Apache License 2.0
