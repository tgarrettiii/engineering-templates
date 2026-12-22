# `__SERVICE_NAME__` Microservice (Quarkus + ECS Fargate + RDS)

Quarkus microservice deployed automatically to AWS ECS Fargate (with optional PostgreSQL RDS) via GitHub Actions across **`dev`**, **`qa`**, and **`prod`**.

## Repository Structure

```text
├── .github/
│   └── workflows/
│       └── ci-cd.yml          # Runs Terraform (plan on PR, apply on main) then builds & deploys Java 21
├── src/
│   └── main/
│       ├── docker/
│       │   └── Dockerfile.jvm # Quarkus container build (exposes port 8080)
│       ├── java/              # Application source code
│       └── resources/
│           └── application.properties
├── pom.xml
└── terraform/
    ├── provider.tf            # AWS provider & S3 remote state backend (<env>-app/__SERVICE_NAME__.tfstate)
    ├── variables.tf           # Service inputs (ports, routes, health check, DB toggle)
    ├── platform_data.tf       # Reads shared VPC, ALB, ECS cluster, SNS & SG outputs from infra-platform
    ├── rds.tf                 # Per-service PostgreSQL RDS instance (Single-AZ in dev/qa, Multi-AZ in prod)
    ├── microservice.tf        # Per-service ECR repo, ALB Target Group & Rule, ECS Service & Auto Scaling
    └── alarms.tf              # CloudWatch alarms for unhealthy targets and RDS CPU/storage
```

---

## Service Configuration (`terraform/variables.tf`)

* **Service Name:** `__SERVICE_NAME__`
* **ALB Route Path:** `__ROUTE_PATHS__`
* **ALB Listener Priority:** `__PRIORITY__`
* **Health Check Path:** `/q/health`
* **Dedicated RDS Enabled:** `__CREATE_DB__` (`__DB_NAME__`)

---

## Quarkus Database Configuration

When `create_database = true`, ECS Fargate automatically injects the RDS endpoint and AWS Secrets Manager credentials into your container as environment variables at runtime:

| Environment Variable | Source | Example Value |
| :--- | :--- | :--- |
| `DB_HOST` | RDS Instance Endpoint | `dev-__SERVICE_NAME__https://amazonaws.com` |
| `DB_PORT` | Static PostgreSQL Port | `5432` |
| `DB_NAME` | `var.db_name` | `__DB_NAME__` |
| `DB_USER` | AWS Secrets Manager | `dbadmin` |
| `DB_PASSWORD` | AWS Secrets Manager | *(auto-generated & rotated by AWS)* |

Add these properties to `src/main/resources/application.properties` so Quarkus connects automatically:

```properties
quarkus.datasource.db-kind=postgresql
quarkus.datasource.username=\${DB_USER:postgres}
quarkus.datasource.password=\${DB_PASSWORD:postgres}
quarkus.datasource.jdbc.url=jdbc:postgresql://\${DB_HOST:localhost}:\({DB_PORT:5432}/\){DB_NAME:__DB_NAME__}
```

---

## CI/CD Pipeline (`.github/workflows/ci-cd.yml`)

* **Pull Request to `main`:** Runs `terraform plan` (read-only diff) and executes Maven JUnit tests without deploying.
* **Merge / Push to `main`:** Applies Terraform changes to `dev` first, then builds the Java 21 container, pushes `:latest` to `<env>___SERVICE_NAME__` in ECR, and triggers a rolling ECS Fargate deployment.
* **Manual Promotion (`workflow_dispatch`):** Go to **Actions → Application CI/CD → Run workflow** and select **`dev`**, **`qa`**, or **`prod`** from the dropdown to deploy to higher environments.

---

## Running Terraform Manually (Local CLI)

If you need to inspect or apply infrastructure changes locally from inside the `terraform/` directory:

```bash
cd terraform

# Replace <env> with dev, qa, or prod
terraform init -reconfigure -backend-config="key=<env>-app/__SERVICE_NAME__.tfstate"

terraform plan \
  -var="environment=<env>" \
  -var="service_name=__SERVICE_NAME__"

terraform apply \
  -var="environment=<env>" \
  -var="service_name=__SERVICE_NAME__"
```