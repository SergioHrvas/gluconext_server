[English](README.md) · [Español](README.es.md)

# GlucoNext Server

Plataforma de salud digital (mHealth) para la monitorización de glucosa en pacientes diabéticos, construida sobre [CARP](https://carp.cachet.dk/) (Copenhagen Research Platform, DTU).

Monorepo con arquitectura de microservicios event-driven: los datos de wearables y smartphones fluyen desde CARP Web Services a través de RabbitMQ hacia procesadores, analíticas y recomendaciones, expuestos a las aplicaciones frontend mediante BFFs.

## Arquitectura

### Pipeline event-driven (ingesta de datos)

```
Dispositivos (wearables / smartphones)
          │
          ▼
┌──────────────────────────────┐     ┌────────────┐
│  CARP Web Services (Kotlin)  │────►│ RabbitMQ   │  (eventos internos CARP)
│  ├ estudios, deployments     │     └────────────┘
│  ├ data streams, exports     │     ┌────────────┐
│  └ gestión de usuarios       │────►│ Mailhog    │  (emails)
└──┬───────────┬───────────────┘     └────────────┘
   │           │
   │ JDBC      │ OIDC
   ▼           ▼
┌────────┐  ┌──────────┐
│Postgres│  │ Keycloak │  ◄── Autenticación OAuth2/OIDC para todos los servicios
│ (carp) │  └──────────┘
└───┬────┘
    │ LISTEN/NOTIFY
    ▼
┌─────────────────────────────┐     ┌──────────────┐
│     CARP Mirroring (Python) │────►│ Postgres     │  (estado mirroring)
└──────────┬──────────────────┘     │ (mirroring)  │
           │                        └──────────────┘
           │ AMQP publish → exchange: gluconext.events
           │ routing key = data_type de cada medición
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
      └───────┬────────┘                    │ (sin consumidor)
              ▼                             ▼
     ┌──────────────────┐
     │  Recommendation  │
     │  └► Postgres     │
     │   (recommendation)│
     └──────────────────┘
```

**Nota:** las analíticas también consultan datos históricos al Data API Composer por HTTP (flechas omitidas por claridad, ver tabla de relaciones más abajo).

### Capa de consulta (HTTP)

```
┌──────────────────┐       ┌────────────────────────┐
│Data API Composer │       │Analytics API Composer  │
│  agrega:         │       │  agrega:               │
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
└──────────────────────┬───────────────────────┘
                       │
                       ▼
              ┌──────────────────┐     Keycloak
              │ GlucoNext Webapp │────► (OIDC)
              └──────────────────┘

┌─────────────────────────────────────────────┐
│              Patient BFF                     │
│  proxy: data-queries, analytics-queries,     │
│         recommendations                      │
└──────────────────────┬───────────────────────┘
                       │
                       ▼
              ┌───────────────────┐    Keycloak
              │ App Móvil Patient │────► (OIDC)
              └───────────────────┘

┌──────────────────┐                 ┌────────────────┐
│   CARP Portal    │─── HTTP proxy──►│ CARP Web Serv. │
│  (dashboard inv.)│─── HTTP ──────►│ Patient-Doctor │
└──────────────────┘                 └────────────────┘
```

## Stack tecnológico

| Capa | Tecnología |
|------|------------|
| Frontend | React 19, TypeScript, Vite 7, MUI 7, Tailwind CSS |
| BFFs / API Services | Java 17, Spring Boot 4, Maven, WebFlux |
| CARP Core | Kotlin, Spring Boot, Gradle, Flyway |
| Procesadores / Analíticas / Recomendación | Python 3.12, FastAPI, SQLAlchemy 2, Pika |
| Mensajería | RabbitMQ (exchange topic `gluconext.events`) |
| Bases de datos | PostgreSQL 17 (CARP, patient-doctor, recommendation), TimescaleDB (procesadores y analíticas) |
| Autenticación | Keycloak 25, OAuth2 / OIDC |
| Monitorización | Prometheus, Grafana, Node Exporter |
| Infraestructura | Docker Compose v2 / Swarm (réplicas en producción) |
| CI/CD | GitHub Actions → deploy SSH a producción |

## Estructura del repositorio

```
├── api-services/                     # Servicios API (Java / Spring Boot)
│   ├── api-composers/                # Compositores que agregan datos de microservicios
│   │   ├── data-api-composer/
│   │   └── analytics-api-composer/
│   ├── backends-for-frontend/        # BFFs con autenticación OAuth2
│   │   ├── doctor-web-app-bff/
│   │   └── patient-mobile-app-bff/
│   └── patient-doctor/               # Gestión de relaciones paciente-médico
│
├── analytics/                        # Microservicios de analítica (Python)
│   ├── glucose-mean-analytics/
│   ├── glucose-trend-analytics/
│   └── glucose-weight-linear-analytics/
│
├── processors/                       # Procesadores de datos (Python)
│   ├── glucose-processor/
│   ├── glucose-rounded-processor/
│   └── step-processor/
│
├── carp-services/                    # Servicios CARP
│   ├── gluconext-carp-webservices/   # Monolito modular Kotlin (core CARP)
│   └── carp-mirroring/              # Puente PostgreSQL → RabbitMQ
│
├── recommendation/                   # Recomendaciones por umbrales (Python)
│
├── webapps/                          # Aplicaciones web frontend
│   ├── gluconext-webapp/             # App principal (médico / paciente)
│   └── carp-portal/                  # Dashboard de investigación CARP
│
└── infrastructure/                   # Orquestación Docker Compose y despliegue
    ├── docker-compose.yml
    ├── deployment.sh
    └── deployment/                   # Config de Postgres, RabbitMQ, Keycloak, monitoring
```

## Inicio rápido

### Requisitos

- Docker y plugin Compose v2
- Git

### Levantar el entorno

```bash
git clone <url-del-repositorio>
cd gluconext_server/infrastructure

cp .env.example .env
# Editar .env: KC_URL, credenciales, puertos…

./deployment.sh
```

El script crea la red Docker, los volúmenes necesarios y levanta todos los servicios con `docker compose up` (desarrollo) o `docker stack deploy` con `./deployment.sh -s` (producción con réplicas).

Para reconstruir desde cero:

```bash
./deployment.sh -r   # elimina contenedores e imágenes
./deployment.sh      # levanta de nuevo
```

Ver la [documentación de infraestructura](infrastructure/README.es.md) para más detalles sobre perfiles, variables de entorno y acceso a servicios.

## CI/CD

El workflow unificado (`.github/workflows/cicd.yml`) ejecuta CI en paralelo para cada tecnología y despliega automáticamente a producción tras merge a `main`.

### CI (en push/PR a `develop` y `main`)

| Job | Qué valida |
|-----|------------|
| **Maven** (×5) | Build y tests de los servicios Java (patient-doctor, BFFs, compositores) |
| **Gradle** | Build y tests de CARP Web Services (Kotlin) |
| **Python** (×8) | Instalación de dependencias y pytest para procesadores, analíticas, recomendación y mirroring |
| **Web carp-portal** | Lint y build con Bun |
| **Web gluconext-webapp** | Lint y build con Node 22 |
| **Docker Compose** | Validación de sintaxis del compose |

### CD (solo push a `main`)

Tras CI verde, despliega por SSH al servidor de producción: `git pull --ff-only` + `docker compose up -d --build`.

## Documentación por componente

### Servicios CARP

| Componente | Documentación |
|------------|---------------|
| CARP Web Services | [README](carp-services/gluconext-carp-webservices/README.md) · [Serialización WS](carp-services/gluconext-carp-webservices/docs/ws-serialization.md) · [Recursos WS](carp-services/gluconext-carp-webservices/docs/ws-resources.md) · [Data Streams](carp-services/gluconext-carp-webservices/docs/ws-datastream.md) · [Tipos de datos](carp-services/gluconext-carp-webservices/docs/input-data-types.md) · [Exportaciones](carp-services/gluconext-carp-webservices/docs/ws-exports.md) |
| CARP Mirroring | [README](carp-services/carp-mirroring/README.es.md) |
| Keycloak Theme | [README](carp-services/gluconext-carp-webservices/keycloak-theme/README.md) |

### Procesadores (Python)

| Componente | Documentación |
|------------|---------------|
| Glucose Processor | [README](processors/glucose-processor/README.md) |
| Glucose Rounded Processor | [README](processors/glucose-rounded-processor/README.md) |
| Step Processor | [README](processors/step-processor/README.md) |

### Analíticas (Python)

| Componente | Documentación |
|------------|---------------|
| Glucose Mean Analytics | [README](analytics/glucose-mean-analytics/README.md) |
| Glucose Trend Analytics | [README](analytics/glucose-trend-analytics/README.md) |
| Glucose Weight Linear Analytics | [README](analytics/glucose-weight-linear-analytics/README.md) |

### Recomendación

| Componente | Documentación |
|------------|---------------|
| Recommendation | [README](recommendation/README.md) |

### API Services (Java / Spring Boot)

| Componente | Documentación |
|------------|---------------|
| API Composers (índice) | [README](api-services/api-composers/README.es.md) |
| Data API Composer | [README](api-services/api-composers/data-api-composer/README.es.md) |
| Analytics API Composer | [README](api-services/api-composers/analytics-api-composer/README.es.md) |
| Doctor Web App BFF | [README](api-services/backends-for-frontend/doctor-web-app-bff/README.es.md) |
| Patient Mobile App BFF | [README](api-services/backends-for-frontend/patient-mobile-app-bff/README.es.md) |

### Aplicaciones web

| Componente | Documentación |
|------------|---------------|
| GlucoNext Webapp | [README](webapps/gluconext-webapp/README.es.md) |
| CARP Portal | [README](webapps/carp-portal/README.md) · [IDs anónimos](webapps/carp-portal/docs/anon-participant-ids.md) · [Changelog](webapps/carp-portal/CHANGELOG.md) |

### Infraestructura

| Componente | Documentación |
|------------|---------------|
| Docker Compose y despliegue | [README](infrastructure/README.es.md) |
