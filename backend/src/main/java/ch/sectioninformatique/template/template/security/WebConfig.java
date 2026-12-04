package ch.sectioninformatique.template.template.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.Arrays;
import java.util.List;

/**
 * Web configuration class for the application.
 * This class configures web-related settings including:
 * - CORS (Cross-Origin Resource Sharing) configuration, shared by the CORS
 *   filter below and the Spring Security filter chain ({@link SecurityConfig})
 * - Web MVC settings
 * - Filter registration
 */
@Configuration
@EnableWebMvc
public class WebConfig {

    /** Maximum age of CORS preflight response cache in seconds (1 hour) */
    private static final Long MAX_AGE = 3600L;

    /** Order of the CORS filter to ensure it runs before Spring Security filter */
    private static final int CORS_FILTER_ORDER = -102;

    /** Origins allowed when {@code CORS_ALLOWED_ORIGINS} is not set: the local dev servers */
    private static final String DEFAULT_ALLOWED_ORIGINS =
            "http://localhost:8080,http://localhost:3000,http://localhost:4000";

    /**
     * Origins allowed to call the API, from the comma-separated
     * {@code CORS_ALLOWED_ORIGINS} environment variable. Defaults to the local
     * frontend dev servers; set it to the frontend URL(s) in production.
     */
    private final List<String> allowedOrigins;

    /**
     * Constructs the web configuration.
     *
     * @param allowedOrigins the comma-separated origins allowed to call the API;
     *                       when missing or blank (as docker compose passes a
     *                       variable absent from .env), the local dev servers
     */
    public WebConfig(@Value("${CORS_ALLOWED_ORIGINS:}") String allowedOrigins) {
        String origins = allowedOrigins.isBlank() ? DEFAULT_ALLOWED_ORIGINS : allowedOrigins;
        this.allowedOrigins = Arrays.stream(origins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();
    }

    /**
     * The CORS configuration of the API, applied to every path:
     * - Allows requests from the configured origins only
     * - Permits specific HTTP methods (GET, POST, PUT, DELETE, OPTIONS)
     * - Allows required headers (Authorization, Content-Type, Accept)
     * - Supports credentials
     * - Sets preflight response cache duration
     *
     * <p>Being named {@code corsConfigurationSource}, it is also the one used by
     * Spring Security's {@code cors()} configuration.
     *
     * @return the CORS configuration source
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowCredentials(true);
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedHeaders(Arrays.asList(
                HttpHeaders.AUTHORIZATION,
                HttpHeaders.CONTENT_TYPE,
                HttpHeaders.ACCEPT));
        config.setAllowedMethods(Arrays.asList(
                HttpMethod.GET.name(),
                HttpMethod.POST.name(),
                HttpMethod.PUT.name(),
                HttpMethod.DELETE.name(),
                HttpMethod.OPTIONS.name()));
        config.setMaxAge(MAX_AGE);
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    /**
     * Registers a CORS filter, applying {@link #corsConfigurationSource()},
     * configured to run before the Spring Security filter chain.
     *
     * @return FilterRegistrationBean containing the configured CORS filter
     */
    @Bean
    public FilterRegistrationBean<CorsFilter> corsFilter() {
        FilterRegistrationBean<CorsFilter> bean = new FilterRegistrationBean<CorsFilter>(
                new CorsFilter(corsConfigurationSource()));

        // should be set order to -100 because we need to CorsFilter before
        // SpringSecurityFilter
        bean.setOrder(CORS_FILTER_ORDER);
        return bean;
    }
}
