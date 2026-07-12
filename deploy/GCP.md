# GCP Cloud Run Deployment — arivoli-auth-service

Deploy using:

- `SPRING_PROFILES_ACTIVE=gcp`
- `APP_ENV=dev|qa|uat|prod`
- env file from `env/env.gcp.<stage>.yaml`
- container port **8082** (same as local; do not change)

Context path: `/api/auth`  
Health: `GET /api/auth/actuator/health`

## Prerequisites

- GCP project: `arivoli-academy`
- Region: `asia-south1`
- Cloud SQL: `arivoli-academy:asia-south1:arivoli-academy-db` (same instance as academy-user-service)
- MySQL user `academy_user` (same user / password secret as academy-user-service)
- Artifact Registry: `arivoli-services`
- Database `arivoli_auth_db` created on that instance

## 1. Create database (reuse existing user)

```sql
CREATE DATABASE IF NOT EXISTS arivoli_auth_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

-- Reuse academy_user from academy-user-service (same password)
GRANT ALL PRIVILEGES ON arivoli_auth_db.* TO 'academy_user'@'%';
FLUSH PRIVILEGES;
```

Secrets (reuse existing; create JWT only if missing):

```bash
# Already used by academy-user-service:
# --set-secrets=DB_PASSWORD=academy-db-password:latest

echo -n "your-shared-jwt-secret-at-least-32-chars" | gcloud secrets create arivoli-jwt-secret --data-file=-
```

Use the **same** `arivoli-jwt-secret` value for auth (`AUTH_JWT_SECRET`), user (`JWT_SECRET`), and orchestration (`JWT_SECRET`).

## 2. Build and push image

From this repository root:

```bash
gcloud auth configure-docker asia-south1-docker.pkg.dev

docker build -t asia-south1-docker.pkg.dev/arivoli-academy/arivoli-services/arivoli-auth-service:latest .
docker push asia-south1-docker.pkg.dev/arivoli-academy/arivoli-services/arivoli-auth-service:latest
```

## 3. Deploy to Cloud Run

| Stage | Env file |
|-------|----------|
| dev | `env/env.gcp.dev.yaml` |
| qa | `env/env.gcp.qa.yaml` |
| uat | `env/env.gcp.uat.yaml` |
| prod | `env/env.gcp.prod.yaml` |

```bash
gcloud run deploy arivoli-auth-service \
  --project=arivoli-academy \
  --region=asia-south1 \
  --platform=managed \
  --image=asia-south1-docker.pkg.dev/arivoli-academy/arivoli-services/arivoli-auth-service:latest \
  --add-cloudsql-instances=arivoli-academy:asia-south1:arivoli-academy-db \
  --env-vars-file=env/env.gcp.prod.yaml \
  --set-secrets=DB_PASSWORD=academy-db-password:latest,AUTH_JWT_SECRET=arivoli-jwt-secret:latest \
  --allow-unauthenticated \
  --port=8082 \
  --memory=512Mi \
  --cpu=1 \
  --min-instances=0 \
  --max-instances=3
```

Do **not** set `PORT` in the env file. Cloud Run injects it from `--port=8082`.

After deploy, capture the service URL (needed by orchestration):

```bash
gcloud run services describe arivoli-auth-service \
  --project=arivoli-academy \
  --region=asia-south1 \
  --format='value(status.url)'
```

Example: `https://arivoli-auth-service-xxxxx-as.a.run.app`

## 4. Verify

```bash
curl "$(gcloud run services describe arivoli-auth-service --project=arivoli-academy --region=asia-south1 --format='value(status.url)')/api/auth/actuator/health"
```

## IAM

```bash
PROJECT_NUMBER=$(gcloud projects describe arivoli-academy --format='value(projectNumber)')
SA="${PROJECT_NUMBER}-compute@developer.gserviceaccount.com"

gcloud projects add-iam-policy-binding arivoli-academy \
  --member="serviceAccount:${SA}" \
  --role="roles/cloudsql.client"

gcloud projects add-iam-policy-binding arivoli-academy \
  --member="serviceAccount:${SA}" \
  --role="roles/secretmanager.secretAccessor"
```

## Notes

- Prefer exposing only **orchestration** to browsers. Auth can later use `--ingress=internal` once orchestration can reach it.
- Feign base URL is the Cloud Run origin only — no `/api/auth` suffix.
