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

## Framework Dependencies

- `arivoli-maan-core` — API models and exceptions
- `arivoli-maan-web` — standard API responses and filters
- `arivoli-maan-data` — repository standards
- `arivoli-maan-security` — JWT validation and current user context

## API Endpoints

Base URL (local): **http://localhost:8081/api/auth**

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

Swagger UI (local profile): **http://localhost:8081/api/auth/swagger-ui.html**

## Local Run

### Prerequisites

- Java 21
- MySQL 8+

### Environment setup

Copy `env/env.local.example` to `env/env.local.dev` and adjust values.

PowerShell:

```powershell
Get-Content env/env.local.dev | ForEach-Object {
  if ($_ -match '^\s*([^#=]+)=(.*)$') {
    [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), 'Process')
  }
}
./gradlew bootRun
```

Service starts on **http://localhost:8081/api/auth**

## Docker

Build from the repository root (includes Maan framework composite builds):

```bash
docker build -f api-services/arivoli-auth-service/Dockerfile .
```

Run with env file:

```bash
docker run --env-file api-services/arivoli-auth-service/env/env.docker.dev -p 8081:8081 <image-id>
```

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
| `PORT` | Server port (default `8081`) |
| `APP_ENV` | Environment label for info endpoint |
| `DB_HOST` | MySQL host |
| `DB_PORT` | MySQL port |
| `DB_NAME` | Database name (default `arivoli_auth`) |
| `DB_USERNAME` | Database username |
| `DB_PASSWORD` | Database password |
| `AUTH_JWT_SECRET` | HMAC JWT secret |
| `AUTH_JWT_ACCESS_TOKEN_MINUTES` | Access token lifetime |
| `AUTH_JWT_REFRESH_TOKEN_DAYS` | Refresh token lifetime |
| `APP_CORS_ALLOWED_ORIGINS` | Allowed CORS origins |

## Build & Test

```bash
./gradlew clean build
```

Tests use in-memory H2 with Flyway migrations.

## License

Apache License 2.0
