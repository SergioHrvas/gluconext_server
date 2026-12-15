[English](README.md) · [Español](README.es.md)

# patient-mobile-app-bff

Backend for Frontend (BFF) para la **app movil del paciente**. Expone `POST /api/patient-dashboard` que combina en paralelo datos, analiticas y ultima recomendacion usando el `sub` del JWT como `patientId`. Autenticacion OAuth2 (Keycloak).

## Que hace

1. Valida JWT Bearer (resource server OAuth2).
2. `POST /api/patient-dashboard`: llama en paralelo a Data API Composer, Analytics API Composer y al microservicio de recomendaciones.
3. Respuesta con claves `data`, `analytics`, `latestRecommendation` (puede ser `null` si no hay recomendacion).

## Conexiones

| Componente | Variables tipicas |
|-------------|-------------------|
| Data API Composer | `DATA_API_COMPOSER_HOST`, `DATA_API_COMPOSER_PORT` |
| Analytics API Composer | `ANALYTICS_API_COMPOSER_HOST`, `ANALYTICS_API_COMPOSER_PORT` |
| Recomendaciones | `RECOMMENDATION_HOST`, `RECOMMENDATION_PORT` |
| Keycloak | `KEYCLOAK_URL`, `KEYCLOAK_REALM` |

Las URLs base se construyen en `application.properties` como `http://host:puerto`.

## Variables de entorno

| Variable | Descripcion |
|----------|-------------|
| `SERVER_PORT` | Puerto del BFF (default `9090` en `application.properties`). |
| `DATA_API_COMPOSER_HOST`, `DATA_API_COMPOSER_PORT` | Compositor de datos. |
| `ANALYTICS_API_COMPOSER_HOST`, `ANALYTICS_API_COMPOSER_PORT` | Compositor de analiticas. |
| `RECOMMENDATION_HOST`, `RECOMMENDATION_PORT` | Servicio de recomendaciones (Python, puerto interno habitual `6011`). |
| `KEYCLOAK_URL` | URL base del servidor Keycloak para issuer y JWK. |
| `KEYCLOAK_REALM` | Realm OIDC (p. ej. `Carp`). |

Propiedades Spring equivalentes: `data.api.composer.url`, `analytics.api.composer.url`, `recommendation.microservice.url`, y las dos propiedades OAuth2 resource server para JWT.

## Ejecucion local

```bash
cd api-services/backends-for-frontend/patient-mobile-app-bff

export DATA_API_COMPOSER_HOST=localhost DATA_API_COMPOSER_PORT=6010
export ANALYTICS_API_COMPOSER_HOST=localhost ANALYTICS_API_COMPOSER_PORT=6020
export RECOMMENDATION_HOST=localhost RECOMMENDATION_PORT=6011
export KEYCLOAK_URL=http://localhost:8080
export KEYCLOAK_REALM=Carp

mvn spring-boot:run
```

Por defecto el BFF escucha en **9090** (`server.port`).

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

En el monorepo suele usarse el servicio definido en `infrastructure/docker-compose.yml`, que ya pasa estas variables desde el `.env`.

## API

- `POST /api/patient-dashboard`: cabecera `Authorization: Bearer <JWT>`.

Ejemplo de cuerpo:

```json
{
  "studyId": "study-001",
  "startDate": "2026-04-01T00:00:00",
  "endDate": "2026-04-02T00:00:00",
  "dataTypes": ["glucose"],
  "analyticsTypes": ["glucose_mean"]
}
```
