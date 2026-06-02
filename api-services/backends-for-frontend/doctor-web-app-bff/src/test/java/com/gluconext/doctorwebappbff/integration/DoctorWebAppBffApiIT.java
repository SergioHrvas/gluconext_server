package com.gluconext.doctorwebappbff.integration;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

import java.io.IOException;
import java.util.List;
import java.util.Map;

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

import com.gluconext.doctorwebappbff.support.ReactiveJwtTestSupport;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
@ActiveProfiles("integration")
class DoctorWebAppBffApiIT {

	private static final String DOCTOR_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
	private static final String PATIENT_ID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";

	static MockWebServer patientDoctorServer;
	static MockWebServer dataComposerServer;
	static MockWebServer analyticsComposerServer;
	static MockWebServer recommendationServer;

	@Autowired
	private WebTestClient webTestClient;

	@DynamicPropertySource
	static void registerDownstreamUrls(DynamicPropertyRegistry registry) throws IOException {
		startServers();
		registry.add("patient.doctor.microservice.url", () -> baseUrl(patientDoctorServer));
		registry.add("data.api.composer.url", () -> baseUrl(dataComposerServer));
		registry.add("analytics.api.composer.url", () -> baseUrl(analyticsComposerServer));
		registry.add("recommendation.microservice.url", () -> baseUrl(recommendationServer));
		registry.add("KEYCLOAK_URL", () -> "http://localhost:8080");
		registry.add("KEYCLOAK_REALM", () -> "test");
	}

	private static void startServers() throws IOException {
		if (patientDoctorServer == null) {
			patientDoctorServer = new MockWebServer();
			patientDoctorServer.start();
		}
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
		if (patientDoctorServer != null) {
			patientDoctorServer.shutdown();
		}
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
		drain(patientDoctorServer);
		drain(dataComposerServer);
		drain(analyticsComposerServer);
		drain(recommendationServer);
	}

	private static void drain(MockWebServer server) throws InterruptedException {
		while (server.takeRequest(50, java.util.concurrent.TimeUnit.MILLISECONDS) != null) {
			// vacía peticiones pendientes entre tests
		}
	}

	@Test
	@DisplayName("GET /api/doctors reenvía a patient-doctor y devuelve la lista")
	void getDoctors_proxiesToPatientDoctor() {
		patientDoctorServer.enqueue(new MockResponse()
				.setHeader("Content-Type", "application/json")
				.setBody("""
						[{"id":"%s","name":"María","lastName":"López","userName":"maria","email":"m@test.com","roles":["doctor"]}]
						""".formatted(DOCTOR_ID)));

		webTestClient
				.mutateWith(mockJwt().jwt(ReactiveJwtTestSupport.jwtWithRoles("user", List.of("researcher"))))
				.get()
				.uri("/api/doctors")
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$[0].id").isEqualTo(DOCTOR_ID)
				.jsonPath("$[0].name").isEqualTo("María");
	}

	@Test
	@DisplayName("GET /api/my-patients usa el subject del JWT como doctorId")
	void getMyPatients_usesJwtSubjectAndProxies() throws InterruptedException {
		patientDoctorServer.enqueue(new MockResponse()
				.setHeader("Content-Type", "application/json")
				.setBody("""
						[{"id":"rel-1","patient":{"id":"%s","name":"Ana"},"study":{"id":"study-1","name":"S1"}}]
						""".formatted(PATIENT_ID)));

		webTestClient
				.mutateWith(mockJwt().jwt(ReactiveJwtTestSupport.jwtWithRoles(DOCTOR_ID, List.of("doctor"))))
				.get()
				.uri("/api/my-patients")
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$[0].patient.id").isEqualTo(PATIENT_ID);

		var request = patientDoctorServer.takeRequest();
		org.assertj.core.api.Assertions.assertThat(request.getPath())
				.isEqualTo("/api/doctors/" + DOCTOR_ID + "/patients");
	}

	@Test
	@DisplayName("POST /api/data-queries con cuerpo inválido devuelve 400 sin llamar al composer")
	void postDataQueries_invalidBody_returnsBadRequest() throws InterruptedException {
		webTestClient
				.mutateWith(mockJwt().jwt(ReactiveJwtTestSupport.jwtWithRoles("user", List.of("doctor"))))
				.post()
				.uri("/api/data-queries")
				.contentType(MediaType.APPLICATION_JSON)
				.bodyValue("{}")
				.exchange()
				.expectStatus().isBadRequest();

		org.assertj.core.api.Assertions.assertThat(
				dataComposerServer.takeRequest(200, java.util.concurrent.TimeUnit.MILLISECONDS))
				.isNull();
	}

	@Test
	@DisplayName("POST /api/data-queries válido reenvía al data-api-composer")
	void postDataQueries_validBody_proxiesToComposer() throws InterruptedException {
		dataComposerServer.enqueue(new MockResponse()
				.setHeader("Content-Type", "application/json")
				.setBody("{\"series\":[]}"));

		webTestClient
				.mutateWith(mockJwt().jwt(ReactiveJwtTestSupport.jwtWithRoles("user", List.of("doctor"))))
				.post()
				.uri("/api/data-queries")
				.contentType(MediaType.APPLICATION_JSON)
				.bodyValue("""
						{
						  "patientId": "%s",
						  "studyId": "study-1",
						  "startDate": "2025-01-01",
						  "endDate": "2025-01-02",
						  "dataTypes": ["glucose"]
						}
						""".formatted(PATIENT_ID))
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.series").isArray();

		var request = dataComposerServer.takeRequest();
		org.assertj.core.api.Assertions.assertThat(request.getPath()).isEqualTo("/api/data-queries");
	}

	@Test
	@DisplayName("POST /api/patients/{id}/doctors con cuerpo incompleto devuelve 400")
	void assignPatient_invalidBody_returnsBadRequest() {
		webTestClient
				.mutateWith(mockJwt().jwt(ReactiveJwtTestSupport.jwtWithRoles("user", List.of("researcher"))))
				.post()
				.uri("/api/patients/{patientId}/doctors", PATIENT_ID)
				.contentType(MediaType.APPLICATION_JSON)
				.bodyValue("{\"doctorId\":\"%s\"}".formatted(DOCTOR_ID))
				.exchange()
				.expectStatus().isBadRequest();
	}
}
