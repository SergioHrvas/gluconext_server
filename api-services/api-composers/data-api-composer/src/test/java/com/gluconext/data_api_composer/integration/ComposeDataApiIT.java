package com.gluconext.data_api_composer.integration;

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

import com.gluconext.data_api_composer.infrastructure.config.DataApiProperties;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("integration")
class ComposeDataApiIT {

	static MockWebServer glucoseProcessorServer;
	static MockWebServer stepProcessorServer;

	@Autowired
	private DataApiProperties dataApiProperties;

	@LocalServerPort
	private int port;

	private WebTestClient webTestClient;

	static void ensureServersStarted() throws IOException {
		if (glucoseProcessorServer == null) {
			glucoseProcessorServer = new MockWebServer();
			glucoseProcessorServer.start();
		}
		if (stepProcessorServer == null) {
			stepProcessorServer = new MockWebServer();
			stepProcessorServer.start();
		}
	}

	@AfterAll
	static void shutdownServers() throws IOException {
		if (glucoseProcessorServer != null) {
			glucoseProcessorServer.shutdown();
		}
		if (stepProcessorServer != null) {
			stepProcessorServer.shutdown();
		}
	}

	@BeforeEach
	void setUp() throws Exception {
		ensureServersStarted();
		webTestClient = WebTestClient.bindToServer()
				.baseUrl("http://localhost:" + port)
				.build();
		drainServers();
	}

	private void drainServers() throws InterruptedException {
		drain(glucoseProcessorServer);
		drain(stepProcessorServer);
	}

	private static void drain(MockWebServer server) throws InterruptedException {
		while (server.takeRequest(50, TimeUnit.MILLISECONDS) != null) {
			// vacía cola entre tests
		}
	}

	@Test
	@DisplayName("POST /api/data-queries compone datos del procesador glucose")
	void postDataQueries_singleProcessor_returnsComposedData() throws InterruptedException {
		glucoseProcessorServer.enqueue(jsonResponse("""
				[{"patient_id":"p1","glucose_value":120}]
				"""));

		webTestClient.post()
				.uri("/api/data-queries")
				.contentType(MediaType.APPLICATION_JSON)
				.bodyValue(validRequestBody("[\"glucose\"]"))
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.data").isArray()
				.jsonPath("$.data.length()").isEqualTo(1)
				.jsonPath("$.data[0].glucose_value").isEqualTo(120);

		var request = glucoseProcessorServer.takeRequest(2, TimeUnit.SECONDS);
		Assertions.assertThat(request.getPath()).isEqualTo("/api/data");
		Assertions.assertThat(stepProcessorServer.takeRequest(200, TimeUnit.MILLISECONDS)).isNull();
	}

	@Test
	@DisplayName("POST /api/data-queries con glucose y step agrega resultados de ambos procesadores")
	void postDataQueries_twoProcessors_mergesResults() throws InterruptedException {
		ProcessorMockSupport.configureGlucoseAndStep(dataApiProperties, glucoseProcessorServer, stepProcessorServer);
		glucoseProcessorServer.enqueue(jsonResponse("[{\"type\":\"glucose\"}]"));
		stepProcessorServer.enqueue(jsonResponse("[{\"type\":\"step\"}]"));

		webTestClient.post()
				.uri("/api/data-queries")
				.contentType(MediaType.APPLICATION_JSON)
				.bodyValue(validRequestBody("[\"glucose\",\"step\"]"))
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.data.length()").isEqualTo(2);

		Assertions.assertThat(glucoseProcessorServer.takeRequest(2, TimeUnit.SECONDS).getPath()).isEqualTo("/api/data");
		Assertions.assertThat(stepProcessorServer.takeRequest(2, TimeUnit.SECONDS).getPath()).isEqualTo("/api/data");
	}

	@Test
	@DisplayName("POST /api/data-queries tolera fallo de un procesador y devuelve datos del resto")
	void postDataQueries_whenOneProcessorFails_returnsPartialData() throws InterruptedException {
		ProcessorMockSupport.configureGlucoseAndStep(dataApiProperties, glucoseProcessorServer, stepProcessorServer);
		glucoseProcessorServer.enqueue(new MockResponse().setResponseCode(500));
		stepProcessorServer.enqueue(jsonResponse("[{\"type\":\"step\"}]"));

		webTestClient.post()
				.uri("/api/data-queries")
				.contentType(MediaType.APPLICATION_JSON)
				.bodyValue(validRequestBody("[\"glucose\",\"step\"]"))
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.data.length()").isEqualTo(1)
				.jsonPath("$.data[0].type").isEqualTo("step");
	}

	private static String validRequestBody(String dataTypesJson) {
		return """
				{
				  "patientId": "patient-1",
				  "studyId": "study-1",
				  "startDate": "2025-01-01T00:00:00",
				  "endDate": "2025-01-02T00:00:00",
				  "dataTypes": %s
				}
				""".formatted(dataTypesJson);
	}

	private static MockResponse jsonResponse(String body) {
		return new MockResponse()
				.setHeader("Content-Type", "application/json")
				.setBody(body);
	}
}
