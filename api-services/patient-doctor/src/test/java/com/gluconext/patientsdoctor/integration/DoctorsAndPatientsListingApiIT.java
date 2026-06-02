package com.gluconext.patientsdoctor.integration;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.gluconext.patientsdoctor.domain.model.Patient;
import com.gluconext.patientsdoctor.domain.port.UserPort;
import com.gluconext.patientsdoctor.infrastructure.persistence.PatientJpaRepository;

/**
 * IT ligero: Spring + MockMvc + {@link UserPort} mock (Keycloak).
 * Sin Postgres ni Testcontainers.
 */
@SpringBootTest(properties = {
		"spring.autoconfigure.exclude="
				+ "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
				+ "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
				+ "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration"
})
@AutoConfigureMockMvc
@Import(IntegrationTestKeycloakConfig.class)
@ActiveProfiles("integration")
class DoctorsAndPatientsListingApiIT {

	private static final String DOCTOR_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
	private static final String PATIENT_ID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
	private static final String OTHER_USER_ID = "cccccccc-cccc-cccc-cccc-cccccccccccc";

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private UserPort userPort;

	@MockitoBean
	private PatientJpaRepository patientJpaRepository;

	@Test
	@DisplayName("GET /api/doctors devuelve solo usuarios con rol doctor desde UserPort")
	void getDoctors_returnsOnlyDoctorRoleFromKeycloakMock() throws Exception {
		when(userPort.findUsers()).thenReturn(List.of(
				new Patient(DOCTOR_ID, "María", "López", "maria.lopez", "maria@test.com", List.of("doctor")),
				new Patient(PATIENT_ID, "Ana", "García", "ana", "ana@test.com", List.of("participant")),
				new Patient(OTHER_USER_ID, "Luis", "Ruiz", "luis", "luis@test.com", List.of("researcher"))));

		mockMvc.perform(get("/api/doctors"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isArray())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].id").value(DOCTOR_ID))
				.andExpect(jsonPath("$[0].name").value("María"))
				.andExpect(jsonPath("$[0].lastName").value("López"))
				.andExpect(jsonPath("$[0].userName").value("maria.lopez"))
				.andExpect(jsonPath("$[0].email").value("maria@test.com"))
				.andExpect(jsonPath("$[0].roles[0]").value("doctor"));
	}

	@Test
	@DisplayName("GET /api/doctors sin usuarios doctor en Keycloak devuelve lista vacía")
	void getDoctors_whenNoDoctorRole_returnsEmptyArray() throws Exception {
		when(userPort.findUsers()).thenReturn(List.of(
				new Patient(PATIENT_ID, "Ana", "García", "ana", "ana@test.com", List.of("participant"))));

		mockMvc.perform(get("/api/doctors"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isArray())
				.andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	@DisplayName("GET /api/patients devuelve solo usuarios con rol participant desde UserPort")
	void getPatients_returnsOnlyParticipantRoleFromKeycloakMock() throws Exception {
		when(userPort.findUsers()).thenReturn(List.of(
				new Patient(DOCTOR_ID, "María", "López", "maria.lopez", "maria@test.com", List.of("doctor")),
				new Patient(PATIENT_ID, "Ana", "García", "ana", "ana@test.com", List.of("participant"))));

		mockMvc.perform(get("/api/patients"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isArray())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].id").value(PATIENT_ID))
				.andExpect(jsonPath("$[0].name").value("Ana"))
				.andExpect(jsonPath("$[0].userName").value("ana"))
				.andExpect(jsonPath("$[0].roles[0]").value("participant"));
	}

	@Test
	@DisplayName("GET /api/patients sin usuarios participant en Keycloak devuelve lista vacía")
	void getPatients_whenNoParticipantRole_returnsEmptyArray() throws Exception {
		when(userPort.findUsers()).thenReturn(List.of(
				new Patient(DOCTOR_ID, "María", "López", "maria.lopez", "maria@test.com", List.of("doctor"))));

		mockMvc.perform(get("/api/patients"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isArray())
				.andExpect(jsonPath("$.length()").value(0));
	}
}
