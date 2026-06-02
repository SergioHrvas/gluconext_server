package com.gluconext.data_api_composer.integration;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.gluconext.data_api_composer.domain.model.DataSearchCriteria;
import com.gluconext.data_api_composer.infrastructure.adapter.DataProcessorAdapter;
import com.gluconext.data_api_composer.infrastructure.config.DataApiProperties;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import reactor.test.StepVerifier;

@SpringBootTest
@ActiveProfiles("integration")
class DataProcessorAdapterIT {

	static MockWebServer glucoseProcessorServer;

	@Autowired
	private DataProcessorAdapter adapter;

	@Autowired
	private DataApiProperties dataApiProperties;

	static void ensureServerStarted() throws IOException {
		if (glucoseProcessorServer == null) {
			glucoseProcessorServer = new MockWebServer();
			glucoseProcessorServer.start();
		}
	}

	@AfterAll
	static void shutdown() throws IOException {
		if (glucoseProcessorServer != null) {
			glucoseProcessorServer.shutdown();
		}
	}

	@BeforeEach
	void drain() throws Exception {
		ensureServerStarted();
		ProcessorMockSupport.configureGlucoseOnly(dataApiProperties, glucoseProcessorServer);
		while (glucoseProcessorServer.takeRequest(50, TimeUnit.MILLISECONDS) != null) {
			// vacía cola
		}
	}

	@Test
	@DisplayName("getData llama al procesador HTTP configurado y fusiona la respuesta")
	void getData_callsConfiguredProcessor() throws InterruptedException {
		ProcessorMockSupport.configureGlucoseOnly(dataApiProperties, glucoseProcessorServer);
		glucoseProcessorServer.enqueue(new MockResponse()
				.setHeader("Content-Type", "application/json")
				.setBody("[{\"value\":42}]"));

		DataSearchCriteria criteria = new DataSearchCriteria(
				"patient-1",
				"study-1",
				LocalDateTime.parse("2025-01-01T00:00:00"),
				LocalDateTime.parse("2025-01-02T00:00:00"),
				List.of("glucose"));

		StepVerifier.create(adapter.getData(criteria))
				.assertNext(data -> {
					Assertions.assertThat(data).hasSize(1);
					Assertions.assertThat(data.get(0).get("value")).isEqualTo(42);
				})
				.verifyComplete();

		var request = glucoseProcessorServer.takeRequest(2, TimeUnit.SECONDS);
		Assertions.assertThat(request.getPath()).isEqualTo("/api/data");
		Assertions.assertThat(request.getBody().readUtf8()).contains("patient-1");
	}
}
