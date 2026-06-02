package com.gluconext.patientmobileappbff.support;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.server.SecurityWebFilterChain;

import reactor.core.publisher.Mono;

@Configuration
@EnableWebFluxSecurity
@Profile({"test", "integration"})
public class TestSecurityConfig {

	@Bean
	public SecurityWebFilterChain testSecurityWebFilterChain(ServerHttpSecurity http) {
		http
				.csrf(ServerHttpSecurity.CsrfSpec::disable)
				.authorizeExchange(exchanges -> exchanges.anyExchange().permitAll())
				.oauth2ResourceServer(oauth2 -> oauth2
						.jwt(jwt -> jwt.jwtAuthenticationConverter(testJwtAuthenticationConverter())));
		return http.build();
	}

	private Converter<Jwt, Mono<AbstractAuthenticationToken>> testJwtAuthenticationConverter() {
		return jwt -> {
			Collection<GrantedAuthority> authorities = extractRealmRoles(jwt);
			return Mono.just(new JwtAuthenticationToken(jwt, authorities));
		};
	}

	private Collection<GrantedAuthority> extractRealmRoles(Jwt jwt) {
		Map<String, Object> realmAccess = jwt.getClaim("realm_access");
		if (realmAccess == null) {
			return List.of();
		}
		Object rolesObj = realmAccess.get("roles");
		if (!(rolesObj instanceof List<?> roles)) {
			return List.of();
		}
		return roles.stream()
				.filter(String.class::isInstance)
				.map(r -> "ROLE_" + r)
				.map(SimpleGrantedAuthority::new)
				.collect(Collectors.toList());
	}
}
