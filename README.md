[English](README.md) · [Español](README.es.md)

# GlucoNext Server

Digital health (mHealth) platform for glucose monitoring in diabetic patients, built on [CARP](https://carp.cachet.dk/) (Copenhagen Research Platform, DTU).

Monorepo with event-driven microservices architecture: wearable and smartphone data flow from CARP Web Services through RabbitMQ to processors, analytics, and recommendations, exposed to frontend applications through BFFs.

## Architecture

### Event-driven pipeline (data ingestion)

```
Devices (wearables / smartphones)
          │
          ▼
┌──────────────────────────────┐     ┌────────────┐
│  CARP Web Services (Kotlin)  │────►│ RabbitMQ   │  (CARP internal events)
│  ├ studies, deployments      │     └────────────┘
│  ├ data streams, exports     │     ┌────────────┐
│  └ user management           │────►│ Mailhog    │  (emails)
└──┬───────────┬───────────────┘     └────────────┘
   │           │
   │ JDBC      │ OIDC
   ▼           ▼
┌────────┐  ┌──────────┐
│Postgres│  │ Keycloak │  ◄── OAuth2/OIDC authentication for all services
│ (carp) │  └──────────┘
└───┬────┘
    │ LISTEN/NOTIFY
    ▼
┌─────────────────────────────┐     ┌──────────────┐
│     CARP Mirroring (Python) │────►│ Postgres     │  (mirroring state)
└──────────┬──────────────────┘     │ (mirroring)  │
           │                        └──────────────┘
           │ AMQP publish → exchange: gluconext.events
           │ routing key = data_type of each measurement
           ▼
      ┌─────────┐
      │RabbitMQ │
      └────┬────┘
           │
     ┌─────┼──────────────────────────────┐
     │     │                              │
     │ glucose / glucose_rounded     stepcount
     ▼                                    ▼
┌──────────────────┐              ┌──────────────────┐
│glucose-processor │              │ step-processor   │
│  └► TimescaleDB  │              │  └► TimescaleDB  │
└────────┬─────────┘              └────────┬─────────┘
         │                                 │
     ┌───┘  AMQP (.processed)             AMQP (.processed)
     │
     │  glucose_rounded.processed
     ▼
┌──────────────────────┐
│glucose-rounded-proc. │
│  └► TimescaleDB      │
└────────┬─────────────┘
         │
         │ AMQP (.processed)
    ┌────┴────────────────────────┐
    ▼                 ▼           ▼
┌────────────┐  ┌──────────────┐    ┌──────────────┐
│glucose-mean│  │glucose-weight│    │glucose-trend │
│ analytics  │  │ linear-anal. │    │ analytics    │
│ └►Timesc.  │  │ └►Timesc.    │    │ └►Timesc.    │
└─────┬──────┘  └──────┬───────┘    └──────────────┘
      │                │                     │
      │  AMQP          │ AMQP               │ AMQP
      │  prediction_   │ prediction_        │ trend_
      │  analytics     │ analytics          │ analytics
      └───────┬────────┘                    │ (no consumer)
              ▼                             ▼
     ┌──────────────────┐
     │  Recommendation  │
     │  └► Postgres     │
     │   (recommendation)│
     └──────────────────┘
```

**Note:** analytics also query historical data from the Data API Composer over HTTP (arrows omitted for clarity; see the relationship table below).

### HTTP query layer

```
┌──────────────────┐       ┌────────────────────────┐
│Data API Composer │       │Analytics API Composer  │
│  aggregates:     │       │  aggregates:           │
│  ├ glucose-proc. │ HTTP  │  ├ glucose-mean-anal.  │
│  ├ glucose-r-proc│◄─ ─ ─│  ├ glucose-weight-anal.│
│  └ step-proc.    │       │  └ glucose-trend-anal. │
└───────┬──────────┘       └──────────┬─────────────┘
        │                             │
        │         ┌────────────────┐  │   ┌──────────────────┐
        │         │ Patient-Doctor │  │   │  Recommendation  │
        │         │  └► Postgres   │  │   └────────┬─────────┘
        │         │  └► Keycloak   │  │            │
        │         └───────┬────────┘  │            │
        │                 │           │            │
   ┌────┴─────────────────┼───────────┼────────────┘
   │    HTTP              │           │  HTTP
   ▼                      ▼           ▼
┌─────────────────────────────────────────────┐
│               Doctor BFF                     │
│  proxy: data-queries, analytics-queries,     │
│         recommendations, patients            │
└──────────────────────┬──────────────────────┘
                       │
                       ▼
              ┌──────────────────┐     Keycloak
              │ GlucoNext Webapp │────► (OIDC)
              └──────────────────┘

┌─────────────────────────────────────────────┐
│              Patient BFF                     │
│  proxy: data-queries, analytics-queries,     │
│         recommendations                      │
└──────────────────────┬──────────────────────┘
                       │
                       ▼
              ┌───────────────────┐    Keycloak
              │ Mobile Patient App│────► (OIDC)
              └───────────────────┘

┌──────────────────┐                 ┌────────────────┐
│   CARP Portal    │─── HTTP proxy──►│ CARP Web Serv. │
│  (research dash.)│─── HTTP ──────►│ Patient-Doctor │
└──────────────────┘                 └────────────────┘
```

## Technology stack

| Layer | Technology |
|------|------------|
| Frontend | React 19, TypeScript, Vite 7, MUI 7, Tailwind CSS |
| BFFs / API Services | Java 17, Spring Boot 4, Maven, WebFlux |
| CARP Core | Kotlin, Spring Boot, Gradle, Flyway |
| Processors / Analytics / Recommendation | Python 3.12, FastAPI, SQLAlchemy 2, Pika |
| Messaging | RabbitMQ (topic exchange `gluconext.events`) |
| Databases | PostgreSQL 17 (CARP, patient-doctor, recommendation), TimescaleDB (processors and analytics) |
| Authentication | Keycloak 25, OAuth2 / OIDC |
| Monitoring | Prometheus, Grafana, Node Exporter |
| Infrastructure | Docker Compose v2 / Swarm (production replicas) |
| CI/CD | GitHub Actions → SSH deploy to production |

## Repository structure

```
├── api-services/                     # API services (Java / Spring Boot)
│   ├── api-composers/                # Composers that aggregate microservice data
│   │   ├── data-api-composer/
│   │   └── analytics-api-composer/
│   ├── backends-for-frontend/        # BFFs with OAuth2 authentication
│   │   ├── doctor-web-app-bff/
│   │   └── patient-mobile-app-bff/
│   └── patient-doctor/               # Patient–doctor relationship management
│
├── analytics/                        # Analytics microservices (Python)
│   ├── glucose-mean-analytics/
│   ├── glucose-trend-analytics/
│   └── glucose-weight-linear-analytics/
│
├── processors/                       # Data processors (Python)
│   ├── glucose-processor/
│   ├── glucose-rounded-processor/
│   └── step-processor/
│
├── carp-services/                    # CARP services
│   ├── gluconext-carp-webservices/   # Kotlin modular monolith (CARP core)
│   └── carp-mirroring/              # PostgreSQL → RabbitMQ bridge
│
├── recommendation/                   # Threshold-based recommendations (Python)
│
├── webapps/                          # Frontend web applications
│   ├── gluconext-webapp/             # Main app (doctor / patient)
│   └── carp-portal/                  # CARP research dashboard
│
└── infrastructure/                   # Docker Compose orchestration and deployment
    ├── docker-compose.yml
    ├── deployment.sh
    └── deployment/                   # Postgres, RabbitMQ, Keycloak, monitoring configuration
```

## Quick start

### Requirements

- Docker and Compose plugin v2
- Git

### Start the environment

```bash
git clone <repository-url>
cd gluconext_server/infrastructure

cp .env.example .env
# Edit .env: KC_URL, credentials, ports…

./deployment.sh
```

The script creates the Docker network and required volumes and starts all services with `docker compose up` (development) or `docker stack deploy` with `./deployment.sh -s` (production with replicas).

To rebuild from scratch:

```bash
./deployment.sh -r   # removes containers and images
./deployment.sh      # starts again
```

See the [infrastructure documentation](infrastructure/README.md) for details about profiles, environment variables, and service access.

## CI/CD

The unified workflow (`.github/workflows/cicd.yml`) runs CI in parallel for each technology and automatically deploys to production after merging into `main`.

### CI (on push/PR to `develop` and `main`)

| Job | What it validates |
|-----|------------|
| **Maven** (×5) | Build and tests for Java services (patient-doctor, BFFs, composers) |
| **Gradle** | Build and tests for CARP Web Services (Kotlin) |
| **Python** (×8) | Dependency installation and pytest for processors, analytics, recommendation, and mirroring |
| **Web carp-portal** | Lint and build with Bun |
| **Web gluconext-webapp** | Lint and build with Node 22 |
| **Docker Compose** | Compose syntax validation |

### CD (push to `main` only)

After CI passes, deploy via SSH to the production server: `git pull --ff-only` + `docker compose up -d --build`.

## Component documentation

### CARP services

| Component | Documentation |
|------------|---------------|
| CARP Web Services | [README](carp-services/gluconext-carp-webservices/README.md) · [WS serialization](carp-services/gluconext-carp-webservices/docs/ws-serialization.md) · [WS resources](carp-services/gluconext-carp-webservices/docs/ws-resources.md) · [Data Streams](carp-services/gluconext-carp-webservices/docs/ws-datastream.md) · [Data types](carp-services/gluconext-carp-webservices/docs/input-data-types.md) · [Exports](carp-services/gluconext-carp-webservices/docs/ws-exports.md) |
| CARP Mirroring | [README](carp-services/carp-mirroring/README.md) |
| Keycloak Theme | [README](carp-services/gluconext-carp-webservices/keycloak-theme/README.md) |

### Processors (Python)

| Component | Documentation |
|------------|---------------|
| Glucose Processor | [README](processors/glucose-processor/README.md) |
| Glucose Rounded Processor | [README](processors/glucose-rounded-processor/README.md) |
| Step Processor | [README](processors/step-processor/README.md) |

### Analytics (Python)

| Component | Documentation |
|------------|---------------|
| Glucose Mean Analytics | [README](analytics/glucose-mean-analytics/README.md) |
| Glucose Trend Analytics | [README](analytics/glucose-trend-analytics/README.md) |
| Glucose Weight Linear Analytics | [README](analytics/glucose-weight-linear-analytics/README.md) |

### Recommendation

| Component | Documentation |
|------------|---------------|
| Recommendation | [README](recommendation/README.md) |

### API Services (Java / Spring Boot)

| Component | Documentation |
|------------|---------------|
| API Composers (index) | [README](api-services/api-composers/README.md) |
| Data API Composer | [README](api-services/api-composers/data-api-composer/README.md) |
| Analytics API Composer | [README](api-services/api-composers/analytics-api-composer/README.md) |
| Doctor Web App BFF | [README](api-services/backends-for-frontend/doctor-web-app-bff/README.md) |
| Patient Mobile App BFF | [README](api-services/backends-for-frontend/patient-mobile-app-bff/README.md) |

### Web applications

| Component | Documentation |
|------------|---------------|
| GlucoNext Webapp | [README](webapps/gluconext-webapp/README.md) |
| CARP Portal | [README](webapps/carp-portal/README.md) · [Anonymous IDs](webapps/carp-portal/docs/anon-participant-ids.md) · [Changelog](webapps/carp-portal/CHANGELOG.md) |

### Infrastructure

| Component | Documentation |
|------------|---------------|
| Docker Compose and deployment | [README](infrastructure/README.md) |
