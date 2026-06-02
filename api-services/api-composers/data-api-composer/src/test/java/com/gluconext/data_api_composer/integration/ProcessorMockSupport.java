package com.gluconext.data_api_composer.integration;

import java.util.List;

import com.gluconext.data_api_composer.infrastructure.config.DataApiProperties;
import com.gluconext.data_api_composer.infrastructure.config.ProcessorEntry;

import okhttp3.mockwebserver.MockWebServer;

final class ProcessorMockSupport {

	private ProcessorMockSupport() {
	}

	static void configureGlucoseOnly(DataApiProperties properties, MockWebServer glucoseServer) {
		properties.setProcessors(List.of(entry("glucose", glucoseServer, "/api/data")));
	}

	static void configureGlucoseAndStep(
			DataApiProperties properties,
			MockWebServer glucoseServer,
			MockWebServer stepServer) {
		properties.setProcessors(List.of(
				entry("glucose", glucoseServer, "/api/data"),
				entry("step", stepServer, "/api/data")));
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
