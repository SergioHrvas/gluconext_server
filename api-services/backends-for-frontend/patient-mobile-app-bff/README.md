[English](README.md) · [Español](README.es.md)

# patient-mobile-app-bff

Backend for Frontend (BFF) for the **patient's mobile app**. Exposes `POST /api/patient-dashboard`, which combines data, analytics, and the latest recommendation in parallel using the JWT `sub` as `patientId`. OAuth2 authentication (Keycloak).

## What it does

1. Validates JWT Bearer (resource server OAuth2).
2. `POST /api/patient-dashboard`: calls Data API Composer, Analytics API Composer, and the recommendations microservice in parallel.
3. Responds with the keys `data`, `analytics`, `latestRecommendation` (may be `null` if there is no recommendation).

## Connections

| Component | Typical variables |
|-------------|-------------------|
| Data API Composer | `DATA_API_COMPOSER_HOST`, `DATA_API_COMPOSER_PORT` |
| Analytics API Composer | `ANALYTICS_API_COMPOSER_HOST`, `ANALYTICS_API_COMPOSER_PORT` |
| Recommendations | `RECOMMENDATION_HOST`, `RECOMMENDATION_PORT` |
| Keycloak | `KEYCLOAK_URL`, `KEYCLOAK_REALM` |

Base URLs are built in `application.properties` as `http://host:puerto`.

## Environment variables

| Variable | Description |
|----------|-------------|
| `SERVER_PORT` | BFF port (default `9090` in `application.properties`). |
| `DATA_API_COMPOSER_HOST`, `DATA_API_COMPOSER_PORT` | Data composer. |
| `ANALYTICS_API_COMPOSER_HOST`, `ANALYTICS_API_COMPOSER_PORT` | Analytics composer. |
| `RECOMMENDATION_HOST`, `RECOMMENDATION_PORT` | Recommendations service (Python, usual internal port `6011`). |
| `KEYCLOAK_URL` | Keycloak server base URL for issuer and JWK. |
| `KEYCLOAK_REALM` | OIDC realm (e.g. `Carp`). |

Equivalent Spring properties: `data.api.composer.url`, `analytics.api.composer.url`, `recommendation.microservice.url`, and the two OAuth2 resource server properties for JWT.

## Local execution

```bash
cd api-services/backends-for-frontend/patient-mobile-app-bff

export DATA_API_COMPOSER_HOST=localhost DATA_API_COMPOSER_PORT=6010
export ANALYTICS_API_COMPOSER_HOST=localhost ANALYTICS_API_COMPOSER_PORT=6020
export RECOMMENDATION_HOST=localhost RECOMMENDATION_PORT=6011
export KEYCLOAK_URL=http://localhost:8080
export KEYCLOAK_REALM=Carp

mvn spring-boot:run
```

By default the BFF listens on **9090** (`server.port`).

## Docker (manual)

```bash
docker build -t patient-mobile-app-bff .
docker run --rm -p 9090:9090 \
  -e DATA_API_COMPOSER_HOST=data-api-composer \
  -e DATA_API_COMPOSER_PORT=6010 \
  -e ANALYTICS_API_COMPOSER_HOST=analytics-api-composer \
  -e ANALYTICS_API_COMPOSER_PORT=6020 \
  -e RECOMMENDATION_HOST=recommendation \
  -e RECOMMENDATION_PORT=6011 \
  -e KEYCLOAK_URL=http://TU_HOST_KEYCLOAK:8080 \
  -e KEYCLOAK_REALM=Carp \
  patient-mobile-app-bff
```

In the monorepo, the service defined in `infrastructure/docker-compose.yml` is usually used; it already passes these variables from `.env`.

## API

- `POST /api/patient-dashboard`: `Authorization: Bearer <JWT>` header

Example request body:

```json
{
  "studyId": "study-001",
  "startDate": "2026-04-01T00:00:00",
  "endDate": "2026-04-02T00:00:00",
  "dataTypes": ["glucose"],
  "analyticsTypes": ["glucose_mean"]
}
```
