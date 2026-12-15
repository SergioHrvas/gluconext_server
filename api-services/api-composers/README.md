[English](README.md) · [Español](README.es.md)

# API Composers

This directory contains services that compose and aggregate responses from multiple processors/analytics into a single endpoint for the BFFs.

## Available services

- `data-api-composer`: aggregates raw data from data processors.
- `analytics-api-composer`: aggregates results from analytics microservices.

## Architecture

Both services follow a similar pattern:

1. Receive an HTTP query (`POST`).
2. Map the request to a domain criterion.
3. Iterate through the processor configuration (`application.properties`).
4. Call each requested processor over HTTP.
5. Combine the response into a list of JSON objects.

## Specific documentation

- [`data-api-composer/README.md`](./data-api-composer/README.md)
- [`analytics-api-composer/README.md`](./analytics-api-composer/README.md)
