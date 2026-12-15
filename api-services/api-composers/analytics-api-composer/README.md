[English](README.md) · [Español](README.es.md)

# analytics-api-composer

Spring Boot service that aggregates analytics results from multiple microservices into a single response.

## Stack

- Java 17
- Spring Boot 4
- Maven Wrapper (`./mvnw`)

## Main endpoint

- Method: `POST`
- Path: `/api/analytics-queries`
- HTTP port: **`ANALYTICS_API_COMPOSER_PORT`** (`server.port=${ANALYTICS_API_COMPOSER_PORT}`). In the monorepo stack it is usually **6020**.

### Request

```json
{
  "patientId": "patient-001",
  "studyId": "study-001",
  "startDate": "2026-04-01T00:00:00",
  "endDate": "2026-04-02T00:00:00",
  "analyticsTypes": ["glucose_mean", "glucose_trend"]
}
```

Fields:

- `patientId`: patient identifier.
- `studyId`: study identifier.
- `startDate` and `endDate`: time range (ISO-8601).
- `analyticsTypes`: analytics to query. If omitted, it is interpreted as `all`.

Default configured types:

- `glucose_mean`
- `glucose_weight_linear`
- `glucose_trend`

### Response

```json
{
  "analytics": [
    {
      "type": "glucose_mean",
      "value": 123.4,
      "from": "2026-04-01T00:00:00",
      "to": "2026-04-02T00:00:00"
    }
  ]
}
```

`analytics` contains the union of results returned by the selected microservices.

## Error handling

- If an individual processor fails, the service tries to continue with the rest.
- If all fail and there is no data, it returns `analytics: []`.
- If a processor responds with `404`, it is ignored and the flow continues.

## Processor configuration

File: `src/main/resources/application.properties`

Base properties:

- `apianalytics.processors[n].datatype`
- `apianalytics.processors[n].baseurl`
- `apianalytics.processors[n].datapath`

Example:

```properties
apianalytics.processors[0].datatype=glucose_mean
apianalytics.processors[0].baseurl=http://glucose-mean-analytics:6010
apianalytics.processors[0].datapath=/api/analytics-queries
```

## Local execution

```bash
export ANALYTICS_API_COMPOSER_PORT=6020
./mvnw spring-boot:run
```

## Tests

```bash
./mvnw test
```

## Use with the monorepo Docker Compose

See `data-api-composer`: use `./deployment.sh` from `infrastructure/` or the same pattern `docker compose --profile "${PROFILE}" -p "gluconext-${PROFILE}" up -d analytics-api-composer`. The service receives `ANALYTICS_API_COMPOSER_PORT` from Compose.
