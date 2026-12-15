[English](README.md) · [Español](README.es.md)

# Infrastructure (Docker Compose)

Orchestration for the monorepo's GlucoNext/CARP ecosystem: Spring and Python services, TimescaleDB, RabbitMQ, Keycloak, BFFs, web apps, and monitoring.

## Structure (relative to `infrastructure/`)

```
infrastructure/
├── docker-compose.yml        # Compose services and profiles
├── docker-compose.swarm.yml  # Swarm overlay: replicas, placement, rolling updates
├── deployment.sh             # Classic Compose or Swarm (-s)
├── .env                  # Variables (do not commit; copy from .env.example)
├── .env.example          # Variables template
├── deployment/           # init SQL, RabbitMQ, Keycloak import, Prometheus/Grafana
└── README.md
```

**Build contexts** (paths in `docker-compose.yml`): `../carp-services/`, `../api-services/`, `../processors/`, `../analytics/`, `../recommendation/`, `../webapps/`, etc. The repository must clone the complete monorepo or align those folders with each service's `context`.

## Requirements

- Docker and the Compose v2 plugin
- Network and volumes: the `deployment.sh` script creates the `carp-${PROFILE}` network and external volumes with the `-${PROFILE}` suffix (see *Profile* section).
- `.env` file in this directory (see `.env.example`).

## Getting started

### Compose mode (local development)

```bash
cd infrastructure
cp .env.example .env
# Edit .env: KC_URL, credentials, host/ports for your machine
./deployment.sh
```

### Swarm mode (replicas and high availability)

Swarm can scale stateless services (BFFs, composers, web apps, RabbitMQ processors, etc.) to multiple replicas. Databases, RabbitMQ, and Keycloak remain at **1 replica**.

```bash
cd infrastructure
cp .env.example .env
# Adjust *_REPLICAS in .env (see .env.example)
./deployment.sh -s          # initializes Swarm if needed and deploys the stack
./deployment.sh -rs         # removes the stack, rebuilds images, and deploys again
```

Useful commands:

```bash
docker stack services gluconext-${PROFILE}
docker service scale gluconext-${PROFILE}_doctor-web-app-bff=3
docker service logs -f gluconext-${PROFILE}_doctor-web-app-bff
```

**Migration from classic Compose:** if you already had the `carp-${PROFILE}` network as `bridge`, remove it and let `deployment.sh -s` create an attachable `overlay` network (named volumes are preserved).

**Multiple nodes:** images must exist on each node (private registry or `docker save`/`load`). The `carp-ws` bind volume (`/data/carp/storage/`) requires shared storage or `CAWS_REPLICAS=1`.

Rebuild images and start from scratch (also removes containers/images listed in the script if you use `-r`):

```bash
./deployment.sh -r
./deployment.sh
```

## `PROFILE` profile (in `.env`)

- **`deployment.sh` runs `source .env` and requires `PROFILE`**: it is used for network names (`carp-${PROFILE}`), volumes (`postgres-${PROFILE}`, `rabbitmq-${PROFILE}`, …), and the Compose project (`-p gluconext-${PROFILE}`).
- **Compose service profiles** (do not confuse these with the variable): in the YAML, services use `profiles: [local, production]` or `base` (Keycloak). The script command is `docker compose --profile "${PROFILE}"`, so **`PROFILE` in `.env` must be a profile that exists in the Compose file** (e.g. `local` or `production`).

Recommendation: `PROFILE=local` for development; in another environment, use another value **only if** you have created the network/volumes and use the same `PROFILE` when deploying.

## Important variables (`.env`)

| Group | Examples | Use |
|--------|----------|-----|
| Identity / admin | `ADMIN_USER`, `ADMIN_PASSWORD` | Postgres, Rabbit, Grafana, etc. |
| Keycloak / JWT | `KC_URL`, `KC_PORT`, `KC_REALM`, `KEYCLOAK_ADMIN_*` | BFF issuer, admin API in patient-doctor |
| RabbitMQ | `RABBIT_HOST`, `RABBIT_PORT` | Match `docker-compose` (`rabbitmq` / `5672` on the Docker network) |
| Composers | `DATA_API_COMPOSER_HOST`, `DATA_API_COMPOSER_PORT`, `ANALYTICS_API_COMPOSER_*` | URLs used by BFFs (`http://host:puerto`) |
| Microservices | `RECOMMENDATION_HOST`, `RECOMMENDATION_PORT`, `PATIENT_DOCTOR_*` | Doctor/patient BFF and Compose |
| CORS | `CORS_ALLOWED_ORIGIN_PATTERNS` | BFFs (comma-separated list) |
| **Host** ports | `CAWS_PORT`, `DOCTOR_WEB_APP_BFF_PORT`, `PORTAL_PORT`, `MAILHOG_*`, … | `host:contenedor` publishing |

Approximate complete list: copy `.env.example` and adjust; do not duplicate secrets in documentation.

## Quick access (default ports in `.env.example`)

Actual values depend on your `.env`:

- **CARP WebServices**: `CAWS_URL` / port `CAWS_PORT` (e.g. 8087).
- **Keycloak**: public URL `KC_URL` (must match the **issuer** seen by clients and JWTs).
- **Mailhog UI**: `MAILHOG_UI_PORT` (e.g. 8025).
- **RabbitMQ management**: `RABBIT_MANAGEMENT_PORT` (e.g. 15672).
- **Postgres CARP (host)**: `CARP_POSTGRES_PUBLIC_PORT` → container listens on `POSTGRES_PORT` (5432).
- **Doctor BFF**: `DOCTOR_WEB_APP_BFF_PORT` → container `9090`.
- **Portal**: `PORTAL_PORT` → usually maps to container port 3000.

Prometheus/Grafana are in the Compose `production` profile.

## Network and volumes

- External network: `name: carp-${PROFILE}` (created by `deployment.sh` if it does not exist).
- External volumes named `*-{PROFILE}`: created in a loop in `deployment.sh` before `up`.

To inspect:

```bash
docker network ls | grep carp
docker volume ls | grep -E 'postgres-|rabbitmq-'
```

## Logs and debugging

Compose project used by the script: `-p gluconext-${PROFILE}`.

```bash
docker compose -p "gluconext-${PROFILE}" logs -f <service>
```

Replace `<servicio>` with the service name in `docker-compose.yml` (e.g. `doctor-web-app-bff`, `data-api-composer`).

## Database (reference)

- Username/password: those defined in `.env` (`ADMIN_USER` / `ADMIN_PASSWORD`), except for specific init scripts.
- Databases created by scripts in `deployment/postgres/` (carp, keycloak, patientsdoctor, recommendation, mirroring, etc.).
- From the host, the CARP Postgres port is the **mapped** port (`CARP_POSTGRES_PUBLIC_PORT`), not always 5432.

## Component documentation

- Doctor BFF: `api-services/backends-for-frontend/doctor-web-app-bff/README.md`
- Patient mobile BFF: `api-services/backends-for-frontend/patient-mobile-app-bff/README.md`
- Composers: `api-services/api-composers/*/README.md`
