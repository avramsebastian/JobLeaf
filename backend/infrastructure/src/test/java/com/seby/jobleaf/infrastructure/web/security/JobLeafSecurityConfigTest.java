package com.seby.jobleaf.infrastructure.web.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JobLeafSecurityConfigTest {

    @Test
    @DisplayName("Should allow the configured frontend origins with credentials for every path")
    void corsConfigurationSource_allowsFrontendOrigin() {
        // Given
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/jobleaf/companies/public");

        // When
        CorsConfiguration config = new JobLeafSecurityConfig()
                .corsConfigurationSource(List.of("http://localhost:5173", "https://jobleaf.example"))
                .getCorsConfiguration(request);

        // Then
        assertThat(config).isNotNull();
        assertThat(config.getAllowedOrigins()).containsExactly("http://localhost:5173", "https://jobleaf.example");
        assertThat(config.getAllowedMethods()).containsExactly("*");
        assertThat(config.getAllowedHeaders()).containsExactly("*");
        assertThat(config.getAllowCredentials()).isTrue();
        assertThat(config.getMaxAge()).isEqualTo(3600L);
    }

    @Test
    @DisplayName("Should keep health checks, app info, Prometheus, the error page and the favicon reachable without authentication")
    void infrastructurePaths_includeOperationalEndpoints() {
        assertThat(new PathsConfig().infrastructurePaths())
                .containsExactlyInAnyOrder("/actuator/health/**", "/actuator/info", "/actuator/prometheus", "/error",
                        "/favicon.ico");
    }
}
