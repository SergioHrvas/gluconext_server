[English](README.md) · [Español](README.es.md)

# doctor-web-app-bff

Backend for Frontend (BFF) for the **doctor's web application**. Proxies calls to Data API Composer, Analytics API Composer, recommendations, and patient-doctor; OAuth2 authentication (Keycloak) with JWT.

## What it does

1. Validates JWT Bearer (resource server OAuth2) against the configured realm (`issuer-uri` / JWK).
2. `POST /api/data-queries` and `POST /api/analytics-queries`: forwards the body to the composers.
3. `POST /api/recommendations-queries`: forwards to the recommendations microservice.
4. `GET /api/my-patients`: uses the JWT `sub` as the doctor and calls patient-doctor.

## Connections and stack

| Component | Use |
|------------|-----|
| Data API Composer | Aggregated data (`DATA_API_COMPOSER_*`). |
| Analytics API Composer | Analytics (`ANALYTICS_API_COMPOSER_*`). |
| Recommendation | HTTP (`RECOMMENDATION_*`). |
| patient-doctor | Patients by doctor (`PATIENT_DOCTOR_*`). |
| Keycloak | JWT issuer (`KEYCLOAK_URL`, `KEYCLOAK_REALM`). |

See `src/main/resources/application.properties`: URLs are built as `http://${HOST}:${PUERTO}` except for Keycloak (full issuer).

## Environment variables

Spring Boot maps environment variables to properties (relaxed binding). `infrastructure/` Compose injects these variables into the container.

### Server

| Variable | Description |
|----------|-------------|
| `SERVER_PORT` | BFF HTTP port (defaults to `9090` in properties). |

### Backends (match `application.properties`)

| Variable | Spring property | Description |
|----------|-----------------|-------------|
| `DATA_API_COMPOSER_HOST`, `DATA_API_COMPOSER_PORT` | `data.api.composer.url` | Data API Composer host and port (Docker network). |
| `ANALYTICS_API_COMPOSER_HOST`, `ANALYTICS_API_COMPOSER_PORT` | `analytics.api.composer.url` | Analytics API Composer. |
| `RECOMMENDATION_HOST`, `RECOMMENDATION_PORT` | `recommendation.microservice.url` | Python recommendations microservice. |
| `PATIENT_DOCTOR_HOST`, `PATIENT_DOCTOR_PORT` | `patient.doctor.microservice.url` | patient-doctor (Spring). |

### Keycloak (JWT)

| Variable | Property | Description |
|----------|----------|-------------|
| `KEYCLOAK_URL` | issuer / jwk-set-uri base | Keycloak server base URL (without `/realms/...`; properties append `/realms/${KEYCLOAK_REALM}`). |
| `KEYCLOAK_REALM` | realm in OIDC routes | Defaults to realm `Carp` if not defined. |

Do not use only `KEYCLOAK_HOST`/`KEYCLOAK_PORT` unless you build the URLs yourself; the current project expects **`KEYCLOAK_URL`** and **`KEYCLOAK_REALM`**.

## Local execution

Requirements: JDK 17 and Maven.

```bash
cd api-services/backends-for-frontend/doctor-web-app-bff

export DATA_API_COMPOSER_HOST=localhost DATA_API_COMPOSER_PORT=6010
export ANALYTICS_API_COMPOSER_HOST=localhost ANALYTICS_API_COMPOSER_PORT=6020
export RECOMMENDATION_HOST=localhost RECOMMENDATION_PORT=6011
export PATIENT_DOCTOR_HOST=localhost PATIENT_DOCTOR_PORT=6011
export KEYCLOAK_URL=http://localhost:8080
export KEYCLOAK_REALM=Carp

mvn spring-boot:run
```

Server: `http://localhost:9090` (unless you change `SERVER_PORT`).

## Docker (manual)

Host values must be the **service names** on the Docker network if you run alongside the monorepo Compose:

```bash
docker build -t doctor-web-app-bff .
docker run --rm -p 9090:9090 \
  -e DATA_API_COMPOSER_HOST=data-api-composer \
  -e DATA_API_COMPOSER_PORT=6010 \
  -e ANALYTICS_API_COMPOSER_HOST=analytics-api-composer \
  -e ANALYTICS_API_COMPOSER_PORT=6020 \
  -e RECOMMENDATION_HOST=recommendation \
  -e RECOMMENDATION_PORT=6011 \
  -e PATIENT_DOCTOR_HOST=patient-doctor \
  -e PATIENT_DOCTOR_PORT=6011 \
  -e KEYCLOAK_URL=http://192.168.1.142:8080 \
  -e KEYCLOAK_REALM=Carp \
  doctor-web-app-bff
```

Replace `KEYCLOAK_URL` with the URL that containers and the browser use as the issuer (the same as in the stack `.env`).

## HTTP API

| Method | Route | Description |
|--------|------|-------------|
| `POST` | `/api/data-queries` | `RequestData` (`patientId`, `studyId`, dates, `dataTypes`). |
| `POST` | `/api/analytics-queries` | `RequestAnalytics` (dates, `analyticsTypes`). |
| `POST` | `/api/recommendations-queries` | `RequestRecommendation`. |
| `GET` | `/api/my-patients` | No body; JWT required. |

`Authorization: Bearer <JWT>` header on protected routes.

## Code structure

| Location | Contents |
|-----------|-----------|
| `.../controller` | `ApiController` (WebFlux). |
| `.../dto` | Request records. |
| `.../config` | Security, OAuth2 JWT. |
| `src/main/resources/application.properties` | URL templates and OAuth2 resource server. |
