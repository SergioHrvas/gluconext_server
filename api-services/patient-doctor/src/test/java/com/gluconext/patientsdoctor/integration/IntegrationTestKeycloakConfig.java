package com.gluconext.patientsdoctor.integration;

import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

import org.keycloak.admin.client.Keycloak;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Cliente Keycloak de prueba para IT. Se importa de forma explícita porque en CI el escaneo
 * automático de {@code @Configuration} en test-sources no siempre registra el bean a tiempo.
 */
@TestConfiguration
public class IntegrationTestKeycloakConfig {

	@Bean
	@Primary
	Keycloak keycloakAdminClient() {
		return mock(Keycloak.class, withSettings().defaultAnswer(RETURNS_DEEP_STUBS));
	}
}
