package com.gluconext.patientmobileappbff.integration;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import com.gluconext.patientmobileappbff.support.ReactiveJwtTestSupport;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
@ActiveProfiles("integration")
class PatientMobileAppBffApiIT {

	private static final String PATIENT_ID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";

	static MockWebServer dataComposerServer;
	static MockWebServer analyticsComposerServer;
	static MockWebServer recommendationServer;

	@Autowired
	private WebTestClient webTestClient;

	@DynamicPropertySource
	static void registerDownstreamUrls(DynamicPropertyRegistry registry) throws IOException {
		startServers();
		registry.add("data.api.composer.url", () -> baseUrl(dataComposerServer));
		registry.add("analytics.api.composer.url", () -> baseUrl(analyticsComposerServer));
		registry.add("recommendation.microservice.url", () -> baseUrl(recommendationServer));
		registry.add("KEYCLOAK_URL", () -> "http://localhost:8080");
		registry.add("KEYCLOAK_REALM", () -> "test");
	}

	private static void startServers() throws IOException {
		if (dataComposerServer == null) {
			dataComposerServer = new MockWebServer();
			dataComposerServer.start();
		}
		if (analyticsComposerServer == null) {
			analyticsComposerServer = new MockWebServer();
			analyticsComposerServer.start();
		}
		if (recommendationServer == null) {
			recommendationServer = new MockWebServer();
			recommendationServer.start();
		}
	}

	private static String baseUrl(MockWebServer server) {
		return server.url("/").toString().replaceAll("/$", "");
	}

	@AfterAll
	static void shutdownServers() throws IOException {
		if (dataComposerServer != null) {
			dataComposerServer.shutdown();
		}
		if (analyticsComposerServer != null) {
			analyticsComposerServer.shutdown();
		}
		if (recommendationServer != null) {
			recommendationServer.shutdown();
		}
	}

	@BeforeEach
	void drainPendingRequests() throws InterruptedException {
		drain(dataComposerServer);
		drain(analyticsComposerServer);
		drain(recommendationServer);
	}

	private static void drain(MockWebServer server) throws InterruptedException {
		while (server.takeRequest(50, TimeUnit.MILLISECONDS) != null) {
			// vacía peticiones pendientes entre tests
		}
	}

	@Test
	@DisplayName("POST /api/patient-dashboard con cuerpo inválido devuelve 400")
	void postPatientDashboard_invalidBody_returnsBadRequest() throws InterruptedException {
		webTestClient
				.mutateWith(mockJwt().jwt(ReactiveJwtTestSupport.jwtWithRoles(PATIENT_ID, List.of("participant"))))
				.post()
				.uri("/api/patient-dashboard")
				.contentType(MediaType.APPLICATION_JSON)
				.bodyValue("{\"studyId\":\"study-1\"}")
				.exchange()
				.expectStatus().isBadRequest();

		Assertions.assertThat(dataComposerServer.takeRequest(200, TimeUnit.MILLISECONDS)).isNull();
	}

	@Test
	@DisplayName("POST /api/patient-dashboard agrega data, analytics y última recomendación")
	void postPatientDashboard_aggregatesDownstreamResponses() throws InterruptedException {
		dataComposerServer.enqueue(jsonResponse("{\"data\":{\"glucose\":[]}}"));
		analyticsComposerServer.enqueue(jsonResponse("{\"analytics\":{\"trend\":\"stable\"}}"));
		recommendationServer.enqueue(jsonResponse("{\"recommendation\":{\"text\":\"ok\"}}"));

		webTestClient
				.mutateWith(mockJwt().jwt(ReactiveJwtTestSupport.jwtWithRoles(PATIENT_ID, List.of("participant"))))
				.post()
				.uri("/api/patient-dashboard")
				.contentType(MediaType.APPLICATION_JSON)
				.bodyValue("""
						{
						  "studyId": "study-1",
						  "startDate": "2025-01-01",
						  "endDate": "2025-01-02",
						  "dataTypes": ["glucose"],
						  "analyticsTypes": ["trend"]
						}
						""")
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.data.data.glucose").isArray()
				.jsonPath("$.analytics.analytics.trend").isEqualTo("stable")
				.jsonPath("$.latestRecommendation.recommendation.text").isEqualTo("ok");

		var dataRequest = dataComposerServer.takeRequest(2, TimeUnit.SECONDS);
		Assertions.assertThat(dataRequest.getPath()).isEqualTo("/api/data-queries");
		Assertions.assertThat(dataRequest.getBody().readUtf8()).contains(PATIENT_ID);

		Assertions.assertThat(analyticsComposerServer.takeRequest(2, TimeUnit.SECONDS).getPath())
				.isEqualTo("/api/analytics-queries");
		Assertions.assertThat(recommendationServer.takeRequest(2, TimeUnit.SECONDS).getPath())
				.isEqualTo("/api/recommendations-queries/latest");
	}

	@Test
	@DisplayName("POST /api/last-recommendation con cuerpo inválido devuelve 400")
	void postLastRecommendation_invalidBody_returnsBadRequest() throws InterruptedException {
		webTestClient
				.mutateWith(mockJwt().jwt(ReactiveJwtTestSupport.jwtWithRoles(PATIENT_ID, List.of("participant"))))
				.post()
				.uri("/api/last-recommendation")
				.contentType(MediaType.APPLICATION_JSON)
				.bodyValue("{}")
				.exchange()
				.expectStatus().isBadRequest();

		Assertions.assertThat(recommendationServer.takeRequest(200, TimeUnit.MILLISECONDS)).isNull();
	}

	@Test
	@DisplayName("POST /api/last-recommendation reenvía al servicio de recomendación")
	void postLastRecommendation_proxiesToRecommendation() throws InterruptedException {
		recommendationServer.enqueue(jsonResponse("{\"recommendation\":{\"text\":\"última\"}}"));

		webTestClient
				.mutateWith(mockJwt().jwt(ReactiveJwtTestSupport.jwtWithRoles(PATIENT_ID, List.of("participant"))))
				.post()
				.uri("/api/last-recommendation")
				.contentType(MediaType.APPLICATION_JSON)
				.bodyValue("""
						{
						  "patientId": "%s",
						  "studyId": "study-1",
						  "startDate": "2025-01-01",
						  "endDate": "2025-01-02"
						}
						""".formatted(PATIENT_ID))
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.recommendation.text").isEqualTo("última");

		Assertions.assertThat(recommendationServer.takeRequest(2, TimeUnit.SECONDS).getPath())
				.isEqualTo("/api/recommendations-queries/latest");
	}

	private static MockResponse jsonResponse(String body) {
		return new MockResponse()
				.setHeader("Content-Type", "application/json")
				.setBody(body);
	}
}
