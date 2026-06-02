package com.gluconext.analytics_api_composer.integration;

import java.util.List;

import com.gluconext.analytics_api_composer.infrastructure.config.AnalyticsApiProperties;
import com.gluconext.analytics_api_composer.infrastructure.config.ProcessorEntry;

import okhttp3.mockwebserver.MockWebServer;

final class AnalyticsProcessorMockSupport {

	private AnalyticsProcessorMockSupport() {
	}

	static void configureMeanOnly(AnalyticsApiProperties properties, MockWebServer server) {
		properties.setProcessors(List.of(entry("glucose_mean", server, "/api/analytics-queries")));
	}

	private static ProcessorEntry entry(String dataType, MockWebServer server, String dataPath) {
		ProcessorEntry processor = new ProcessorEntry();
		processor.setDataType(dataType);
		processor.setBaseUrl(baseUrl(server));
		processor.setDataPath(dataPath);
		return processor;
	}

	static String baseUrl(MockWebServer server) {
		return server.url("/").toString().replaceAll("/$", "");
	}
}
