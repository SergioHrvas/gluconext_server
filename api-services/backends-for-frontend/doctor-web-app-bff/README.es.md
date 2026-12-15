[English](README.md) · [Español](README.es.md)

# doctor-web-app-bff

Backend for Frontend (BFF) para la **aplicacion web del medico**. Proxifica llamadas a Data API Composer, Analytics API Composer, recomendaciones y patient-doctor; autenticacion OAuth2 (Keycloak) con JWT.

## Que hace

1. Valida JWT Bearer (resource server OAuth2) contra el realm configurado (`issuer-uri` / JWK).
2. `POST /api/data-queries` y `POST /api/analytics-queries`: reenvian el cuerpo a los compositores.
3. `POST /api/recommendations-queries`: reenvia al microservicio de recomendaciones.
4. `GET /api/my-patients`: usa el `sub` del JWT como medico y llama a patient-doctor.

## Conexiones y stack

| Componente | Uso |
|------------|-----|
| Data API Composer | Datos agregados (`DATA_API_COMPOSER_*`). |
| Analytics API Composer | Analiticas (`ANALYTICS_API_COMPOSER_*`). |
| Recomendacion | HTTP (`RECOMMENDATION_*`). |
| patient-doctor | Pacientes por medico (`PATIENT_DOCTOR_*`). |
| Keycloak | Emisor JWT (`KEYCLOAK_URL`, `KEYCLOAK_REALM`). |

Ver `src/main/resources/application.properties`: las URLs se arman como `http://${HOST}:${PUERTO}` salvo Keycloak (issuer completo).

## Variables de entorno

Spring Boot mapea variables de entorno a propiedades (relaxed binding). El compose de `infrastructure/` inyecta estas variables al contenedor.

### Servidor

| Variable | Descripcion |
|----------|-------------|
| `SERVER_PORT` | Puerto HTTP del BFF (por defecto `9090` en properties). |

### Backends (coinciden con `application.properties`)

| Variable | Propiedad Spring | Descripcion |
|----------|------------------|-------------|
| `DATA_API_COMPOSER_HOST`, `DATA_API_COMPOSER_PORT` | `data.api.composer.url` | Host y puerto del Data API Composer (red Docker). |
| `ANALYTICS_API_COMPOSER_HOST`, `ANALYTICS_API_COMPOSER_PORT` | `analytics.api.composer.url` | Analytics API Composer. |
| `RECOMMENDATION_HOST`, `RECOMMENDATION_PORT` | `recommendation.microservice.url` | Microservicio Python de recomendaciones. |
| `PATIENT_DOCTOR_HOST`, `PATIENT_DOCTOR_PORT` | `patient.doctor.microservice.url` | patient-doctor (Spring). |

### Keycloak (JWT)

| Variable | Propiedad | Descripcion |
|----------|-----------|-------------|
| `KEYCLOAK_URL` | issuer / jwk-set-uri base | URL base del servidor Keycloak (sin `/realms/...`; el properties anade `/realms/${KEYCLOAK_REALM}`). |
| `KEYCLOAK_REALM` | realm en rutas OIDC | Por defecto realm `Carp` si no se define. |

No uses solo `KEYCLOAK_HOST`/`KEYCLOAK_PORT` salvo que construyas tu mismo las URLs; el proyecto actual espera **`KEYCLOAK_URL`** y **`KEYCLOAK_REALM`**.

## Ejecucion local

Requisitos: JDK 17 y Maven.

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

Servidor: `http://localhost:9090` (salvo que cambies `SERVER_PORT`).

## Docker (manual)

Los valores de host deben ser los **nombres de servicio** en la red Docker si ejecutas junto al compose del monorepo:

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

Sustituye `KEYCLOAK_URL` por la URL que los contenedores y el navegador usan como issuer (misma que en `.env` del stack).

## API HTTP

| Metodo | Ruta | Descripcion |
|--------|------|-------------|
| `POST` | `/api/data-queries` | `RequestData` (`patientId`, `studyId`, fechas, `dataTypes`). |
| `POST` | `/api/analytics-queries` | `RequestAnalytics` (fechas, `analyticsTypes`). |
| `POST` | `/api/recommendations-queries` | `RequestRecommendation`. |
| `GET` | `/api/my-patients` | Sin cuerpo; JWT obligatorio. |

Cabecera `Authorization: Bearer <JWT>` en rutas protegidas.

## Estructura del codigo

| Ubicacion | Contenido |
|-----------|-----------|
| `.../controller` | `ApiController` (WebFlux). |
| `.../dto` | Records de peticion. |
| `.../config` | Seguridad, OAuth2 JWT. |
| `src/main/resources/application.properties` | Plantillas de URLs y OAuth2 resource server. |
