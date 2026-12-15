[English](README.md) · [Español](README.es.md)

# API Composers

Este directorio contiene los servicios que componen y agregan respuestas de multiples processors/analytics en un unico endpoint para los BFFs.

## Servicios disponibles

- `data-api-composer`: agrega datos crudos de processors de data.
- `analytics-api-composer`: agrega resultados de microservicios de analytics.

## Arquitectura

Ambos servicios siguen un patron similar:

1. Reciben una busqueda por HTTP (`POST`).
2. Mapean el request hacia un criterio de dominio.
3. Recorren la configuracion de processors (`application.properties`).
4. Llaman por HTTP a cada processor solicitado.
5. Unifican la respuesta en una lista de objetos JSON.


## Documentacion especifica

- [`data-api-composer/README.md`](./data-api-composer/README.es.md)
- [`analytics-api-composer/README.md`](./analytics-api-composer/README.es.md)
