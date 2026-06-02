package com.gluconext.analytics_api_composer.integration;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

import com.gluconext.analytics_api_composer.infrastructure.config.AnalyticsApiProperties;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("integration")
class ComposeAnalyticsApiIT {

	static MockWebServer meanAnalyticsServer;

	@Autowired
	private AnalyticsApiProperties analyticsApiProperties;

	@LocalServerPort
	private int port;

	private WebTestClient webTestClient;

	static void ensureServerStarted() throws IOException {
		if (meanAnalyticsServer == null) {
			meanAnalyticsServer = new MockWebServer();
			meanAnalyticsServer.start();
		}
	}

	@AfterAll
	static void shutdown() throws IOException {
		if (meanAnalyticsServer != null) {
			meanAnalyticsServer.shutdown();
		}
	}

	@BeforeEach
	void setUp() throws IOException {
		ensureServerStarted();
		webTestClient = WebTestClient.bindToServer()
				.baseUrl("http://localhost:" + port)
				.build();
		drain();
	}

	private void drain() throws InterruptedException {
		while (meanAnalyticsServer.takeRequest(50, TimeUnit.MILLISECONDS) != null) {
			// vacía cola
		}
	}

	@Test
	@DisplayName("POST /api/analytics-queries compone analytics del procesador configurado")
	void postAnalyticsQueries_returnsComposedAnalytics() throws InterruptedException {
		AnalyticsProcessorMockSupport.configureMeanOnly(analyticsApiProperties, meanAnalyticsServer);
		meanAnalyticsServer.enqueue(jsonResponse("""
				[{"metric":"mean","value":110}]
				"""));

		webTestClient.post()
				.uri("/api/analytics-queries")
				.contentType(MediaType.APPLICATION_JSON)
				.bodyValue(validRequestBody("[\"glucose_mean\"]"))
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.analytics").isArray()
				.jsonPath("$.analytics.length()").isEqualTo(1)
				.jsonPath("$.analytics[0].metric").isEqualTo("mean");

		Assertions.assertThat(meanAnalyticsServer.takeRequest(2, TimeUnit.SECONDS).getPath())
				.isEqualTo("/api/analytics-queries");
	}

	@Test
	@DisplayName("POST /api/analytics-queries cuando el procesador falla devuelve lista vacía")
	void postAnalyticsQueries_whenProcessorFails_returnsEmptyAnalytics() throws InterruptedException {
		AnalyticsProcessorMockSupport.configureMeanOnly(analyticsApiProperties, meanAnalyticsServer);
		meanAnalyticsServer.enqueue(new MockResponse().setResponseCode(503));

		webTestClient.post()
				.uri("/api/analytics-queries")
				.contentType(MediaType.APPLICATION_JSON)
				.bodyValue(validRequestBody("[\"glucose_mean\"]"))
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.analytics").isArray()
				.jsonPath("$.analytics.length()").isEqualTo(0);
	}

	@Test
	@DisplayName("POST /api/analytics-queries con 404 del procesador devuelve lista vacía sin error HTTP")
	void postAnalyticsQueries_whenProcessorReturns404_returnsEmptyAnalytics() throws InterruptedException {
		AnalyticsProcessorMockSupport.configureMeanOnly(analyticsApiProperties, meanAnalyticsServer);
		meanAnalyticsServer.enqueue(new MockResponse().setResponseCode(404));

		webTestClient.post()
				.uri("/api/analytics-queries")
				.contentType(MediaType.APPLICATION_JSON)
				.bodyValue(validRequestBody("[\"glucose_mean\"]"))
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.analytics.length()").isEqualTo(0);
	}

	private static String validRequestBody(String analyticsTypesJson) {
		return """
				{
				  "patientId": "patient-1",
				  "studyId": "study-1",
				  "startDate": "2025-01-01T00:00:00",
				  "endDate": "2025-01-02T00:00:00",
				  "analyticsTypes": %s
				}
				""".formatted(analyticsTypesJson);
	}

	private static MockResponse jsonResponse(String body) {
		return new MockResponse()
				.setHeader("Content-Type", "application/json")
				.setBody(body);
	}
}
