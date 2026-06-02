package com.gluconext.patientsdoctor.integration;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@Import(IntegrationTestKeycloakConfig.class)
public abstract class AbstractPostgresIntegrationTest {

	@Container
	@ServiceConnection
	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17")
			.withDatabaseName("patientsdoctor")
			.withUsername("test")
			.withPassword("test");
}
