package com.gluconext.patientmobileappbff.support;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.security.oauth2.jwt.Jwt;

public final class ReactiveJwtTestSupport {

	private ReactiveJwtTestSupport() {
	}

	public static Jwt jwtWithRoles(String subject, List<String> roles) {
		return Jwt.withTokenValue("integration-test-token")
				.header("alg", "none")
				.issuedAt(Instant.now())
				.expiresAt(Instant.now().plusSeconds(3600))
				.subject(subject)
				.claim("realm_access", Map.of("roles", roles))
				.build();
	}
}
