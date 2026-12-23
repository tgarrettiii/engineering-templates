# __SERVICE_NAME__

Quarkus Java 21 microservice deployed on **AWS ECS Fargate** behind a shared Application Load Balancer (`<env>-alb`).

---

## Endpoints

| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/api/__SERVICE_NAME__` | Primary service REST endpoint |
| `GET` | `/q/health/live` | SmallRye liveness probe |
| `GET` | `/q/health/ready` | SmallRye readiness probe (used by ALB Target Group health checks) |

---

## Local Development

### Prerequisites
- Java 21 (Eclipse Temurin recommended)
- Docker (for building container images locally)

### Run in Quarkus Dev Mode (Live Reload)
```bash
./mvnw quarkus:dev
```
Once running, test locally at `http://localhost:8080/api/__SERVICE_NAME__` or `http://localhost:8080/q/health/ready`.

### Run Unit Tests
```bash
./mvnw test -B
```

### Build Container Image Locally
```bash
./mvnw package -DskipTests -B
docker build -f src/main/docker/Dockerfile.jvm -t __SERVICE_NAME__:local .
```

---

## CI/CD & Environment Promotion

This repository uses a decoupled build-once CI and deploy-only CD pipeline backed by shared workflows in `tgarrettiii/github-workflows`:

| Workflow File | Trigger | What It Does |
| :--- | :--- | :--- |
| **`.github/workflows/ci.yml`** | Pull Request to `main` | Runs Maven JUnit tests and posts a read-only `terraform plan` for `dev`. |
| **`.github/workflows/ci.yml`** | Push to `main` | Runs unit tests, applies `dev` Terraform infrastructure, builds & pushes the Docker image once (`:sha` & `:latest`), and deploys to `dev`. |
| **`.github/workflows/cd.yml`** | Manual (`workflow_dispatch`) | Promotes an already-built ECR image tag to **`dev`**, **`qa`**, or **`prod`** without recompiling Java. |
| **`.github/workflows/terraform-destroy.yml`** | Manual (`workflow_dispatch`) | Tears down `dev` or `qa` AWS resources after typing `DESTROY __SERVICE_NAME__`. |

*(Tip: After any deployment finishes, click the workflow run in the **Actions** tab and check the **Summary** view for the live ALB URL.)*

---

## Infrastructure & Configuration (`terraform/`)

All AWS infrastructure for this service is defined in `terraform/` and stored in remote S3 state (`<env>-app/__SERVICE_NAME__.tfstate`):

- **ALB Routing (`variables.tf`):** Routes `__ROUTE_PATHS__` at listener priority `__PRIORITY__` to port `8080` (`deregistration_delay = 15s`).
- **Auto Scaling (`microservice.tf`):** Scales ECS Fargate tasks automatically based on CPU (`70%`) and Memory (`75%`) utilization (`1–2` tasks in `dev`/`qa`, `2–6` tasks in `prod`).
- **Optional PostgreSQL RDS (`rds.tf`):** When `create_database = true`, Terraform provisions a dedicated PostgreSQL instance and injects `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, and `DB_PASSWORD` into the ECS task definition automatically.
