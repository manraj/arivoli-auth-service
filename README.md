# Arivoli Auth Service

Central authentication service for Arivoli Academy and future personal products.

## Purpose

This service owns **authentication and identity** only:

- User signup and signin
- JWT access token issuing
- Refresh token lifecycle (issue, rotate, revoke)
- Logout
- Role and permission mapping
- First super admin bootstrap

It does **not** store detailed user profiles or business-specific user data. That belongs in **arivoli-user-service**.

## Tech Stack

- Java 21
- Spring Boot 3.4
- MySQL + Flyway
- Spring Data JPA
- Lombok + MapStruct
- Spring Security + Maan frameworks

## API Endpoints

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

Full URLs follow the pattern `/api/auth/v1/{endpoint}` (e.g. `POST /api/auth/v1/signin`).

Swagger UI (local profile): **http://localhost:8082/api/auth/swagger-ui.html**

## Environment & Secrets

Each runtime environment uses **its own DB username and password**. Do not reuse credentials across local, docker, and cloud.

| Environment | Profile | DB user (example) | Secrets file | Committed |
|-------------|---------|-------------------|--------------|-----------|
| Native local | `local` | `arivoli_auth_local` | `env/env.local.dev` | Template only (`env.local.example`) |
| Docker | `docker` | `arivoli_auth_docker` | `env/env.docker.dev` | Template only (`env.docker.example`) |
| Cloud (GCP) | `gcp` | `arivoli_auth_app` | Secret Manager for `DB_PASSWORD` | Template only (`env.gcp.example`) |

Files with real passwords (`env.local.dev`, `env.docker.dev`, stage YAML with secrets) are **gitignored** and shared manually between developers.

Optional machine-global fallback (also gitignored):

- Linux/macOS: `/usr/local/arivoli/auth-service.local.properties`
- Windows: `C:\ProgramData\Arivoli\auth-service.local.properties`

Override with `ARIVOLI_SECRETS_FILE` if needed.

## Local Run

### Prerequisites

- Java 21
- MySQL 8+ with user `arivoli_auth_local` (or adjust in your dev file)

### Setup (one time)

```bash
cp env/env.local.example env/env.local.dev
# Edit env/env.local.dev with your local DB password and JWT secret
```

### Run

Gradle `bootRun` loads `env/env.local.dev` into the process environment automatically (same effect as the PowerShell env load used by academy-user-service). Values already set in your shell are not overridden.

```bash
./gradlew bootRun
```

Optional PowerShell manual load (same as academy-user-service):

```powershell
Get-Content env\env.local.dev | ForEach-Object {
  if ($_ -match '^\s*(?!#)([^=]+)=(.*)$') {
    Set-Item -Path "env:$($matches[1].Trim())" -Value $matches[2].Trim()
  }
}
./gradlew bootRun
```

Service starts on **http://localhost:8082/api/auth**

## Docker

Build from this service repository root (Maan libs resolve from Maven Central — same pattern as academy-user-service):

```bash
docker build -t arivoli-auth-service .
```

Setup:

```bash
cp env/env.docker.example env/env.docker.dev
# Edit env/env.docker.dev with docker-specific credentials
```

Run:

```bash
docker run --rm --env-file env/env.docker.dev -p 8082:8082 --add-host=host.docker.internal:host-gateway arivoli-auth-service
```

Or start the full stack (auth + user + orchestration) from the orchestration repo:

```bash
cd ../arivoli-orchestration-service
docker compose up --build
```

## Cloud Run (GCP)

See **[deploy/GCP.md](deploy/GCP.md)** for the full runbook (same pattern as `academy-user-service`).

Summary: port **8082**, image `…/arivoli-services/arivoli-auth-service`, secrets `academy-db-password` + `arivoli-jwt-secret` (same DB credentials as academy-user-service), env file `env/env.gcp.<stage>.yaml`.

Use `DB_HOST=host.docker.internal` in `env/env.docker.dev` to reach MySQL on the host.

## Cloud (GCP)

1. Create MySQL user `arivoli_auth_app` with cloud-only password
2. Store `DB_PASSWORD` in Secret Manager
3. Copy `env/env.gcp.example` → `env/env.gcp.<stage>.yaml` (gitignored)
4. Deploy with `--set-secrets=DB_PASSWORD=arivoli-auth-db-password:latest`

Do **not** put `DB_PASSWORD` in committed YAML files.

## Profiles

| Profile | Use case |
|---------|----------|
| `local` | Local development (default) |
| `docker` | Docker Desktop / container runtime |
| `gcp` | Google Cloud SQL |
| `aws` | AWS RDS |
| `azure` | Azure Database for MySQL |

## Environment Variables

| Variable | Description |
|----------|-------------|
| `SPRING_PROFILES_ACTIVE` | Active Spring profile |
| `ARIVOLI_SECRETS_FILE` | Optional override for machine-global secrets path |
| `PORT` | Server port (default `8082`) |
| `APP_ENV` | Environment label for info endpoint |
| `DB_HOST` | MySQL host |
| `DB_PORT` | MySQL port |
| `DB_NAME` | Database name (default `arivoli_auth_db`) |
| `DB_USERNAME` | Database username (per environment) |
| `DB_PASSWORD` | Database password (per environment) |
| `AUTH_JWT_SECRET` | HMAC JWT secret (per environment) |
| `AUTH_JWT_ACCESS_TOKEN_MINUTES` | Access token lifetime |
| `AUTH_JWT_REFRESH_TOKEN_DAYS` | Refresh token lifetime |
| `APP_CORS_ALLOWED_ORIGINS` | Allowed CORS origins |

## Build & Test

```bash
./gradlew clean build
```

Tests use in-memory H2 with Flyway migrations (no secrets file required).

### Upgrading an existing local database

If your database was created before the audit column rename, run this once on MySQL:

```sql
ALTER TABLE auth_users
    RENAME COLUMN created_date TO created_at,
    RENAME COLUMN modified_by TO updated_by,
    RENAME COLUMN modified_date TO updated_at;
DROP INDEX idx_auth_users_created_date ON auth_users;
CREATE INDEX idx_auth_users_created_at ON auth_users (created_at);
ALTER TABLE refresh_tokens RENAME COLUMN created_date TO created_at;
```

Or recreate the database as `arivoli_auth_db` and let Flyway run from scratch.

## License

Apache License 2.0
