package com.gluconext.patientsdoctor.infrastructure.config;

import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.KeycloakBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("!test & !integration")
@ConditionalOnProperty(name = "keycloak.client.enabled", havingValue = "true", matchIfMissing = true)
public class KeycloakConfig {

    @Value("${keycloak.server-url}")
    private String serverUrl;

    @Value("${keycloak.admin-realm:Carp}")
    private String adminRealm;

    @Value("${keycloak.admin-client-id}")
    private String clientId;

    @Value("${keycloak.admin-client-secret:}")
    private String clientSecret;

    @Value("${keycloak.admin-username:}")
    private String adminUsername;

    @Value("${keycloak.admin-password:}")
    private String adminPassword;

    @Bean
    public Keycloak keycloakAdminClient() {
        String realm = (adminRealm != null && !adminRealm.isBlank()) ? adminRealm : "Carp";
        KeycloakBuilder builder = KeycloakBuilder.builder()
                .serverUrl(serverUrl)
                .realm(realm)
                .clientId(clientId);

        if (adminUsername != null && !adminUsername.isBlank()) {
            builder.grantType("password")
                    .username(adminUsername)
                    .password(adminPassword != null ? adminPassword : "");
        } else {
            builder.grantType("client_credentials")
                    .clientSecret(clientSecret);
        }
        return builder.build();
    }
}
