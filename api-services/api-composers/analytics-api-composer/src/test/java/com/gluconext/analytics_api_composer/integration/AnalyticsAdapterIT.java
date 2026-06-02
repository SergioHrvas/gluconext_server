package com.gluconext.analytics_api_composer.integration;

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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;

import com.gluconext.analytics_api_composer.domain.model.AnalyticsSearchCriteria;
import com.gluconext.analytics_api_composer.infrastructure.adapter.AnalyticsAdapter;
import com.gluconext.analytics_api_composer.infrastructure.config.AnalyticsApiProperties;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import reactor.test.StepVerifier;

@SpringBootTest
@ActiveProfiles("integration")
class AnalyticsAdapterIT {

	static MockWebServer meanAnalyticsServer;

	@Autowired
	private AnalyticsAdapter adapter;

	@Autowired
	private AnalyticsApiProperties analyticsApiProperties;

	@AfterAll
	static void shutdown() throws IOException {
		if (meanAnalyticsServer != null) {
			meanAnalyticsServer.shutdown();
		}
	}

	@BeforeEach
	void drain() throws InterruptedException {
		ComposeAnalyticsApiIT.ensureServerStarted();
		AnalyticsProcessorMockSupport.configureMeanOnly(analyticsApiProperties, meanAnalyticsServer);
		while (meanAnalyticsServer.takeRequest(50, TimeUnit.MILLISECONDS) != null) {
			// vacía cola
		}
	}

	@Test
	@DisplayName("getAnalytics invoca el microservicio de analytics vía WebClient")
	void getAnalytics_callsConfiguredProcessor() throws InterruptedException {
		AnalyticsProcessorMockSupport.configureMeanOnly(analyticsApiProperties, meanAnalyticsServer);
		meanAnalyticsServer.enqueue(new MockResponse()
				.setHeader("Content-Type", "application/json")
				.setBody("[{\"trend\":\"up\"}]"));

		AnalyticsSearchCriteria criteria = new AnalyticsSearchCriteria(
				"patient-1",
				"study-1",
				LocalDateTime.parse("2025-01-01T00:00:00"),
				LocalDateTime.parse("2025-01-02T00:00:00"),
				List.of("glucose_mean"));

		StepVerifier.create(adapter.getAnalytics(criteria))
				.assertNext(items -> {
					Assertions.assertThat(items).hasSize(1);
					Assertions.assertThat(items.get(0).get("trend")).isEqualTo("up");
				})
				.verifyComplete();

		Assertions.assertThat(meanAnalyticsServer.takeRequest(2, TimeUnit.SECONDS).getPath())
				.isEqualTo("/api/analytics-queries");
	}
}
