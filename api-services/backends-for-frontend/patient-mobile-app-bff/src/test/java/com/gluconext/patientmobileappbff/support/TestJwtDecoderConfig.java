package com.gluconext.patientmobileappbff.support;

import java.time.Instant;
import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;

import reactor.core.publisher.Mono;

@Configuration
@Profile({"test", "integration"})
public class TestJwtDecoderConfig {

	@Bean
	ReactiveJwtDecoder reactiveJwtDecoder() {
		return token -> Mono.just(Jwt.withTokenValue(token)
				.header("alg", "none")
				.issuedAt(Instant.now())
				.expiresAt(Instant.now().plusSeconds(3600))
				.subject("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb")
				.claim("realm_access", Map.of("roles", java.util.List.of("participant")))
				.build());
	}
}
