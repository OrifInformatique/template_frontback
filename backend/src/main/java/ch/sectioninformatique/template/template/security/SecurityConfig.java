package ch.sectioninformatique.template.template.security;

import lombok.RequiredArgsConstructor;

import org.springframework.context.annotation.Lazy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

import lombok.extern.slf4j.Slf4j;

/**
 * Security configuration class for the application.
 * This class configures Spring Security settings including:
 * - Authentication and authorization rules
 * - CORS configuration
 * - JWT filter integration
 * - Session management
 * - Exception handling
 * 
 * The configuration ensures:
 * - Secure endpoints with appropriate authorization
 * - Cross-origin request handling
 * - Session management
 * - Custom authentication failure handling
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
@Slf4j
public class SecurityConfig {

    /**
     * Entry point for handling authentication failures.
     * This component:
     * - Provides custom responses for unauthenticated requests
     * - Formats error messages in JSON
     * - Sets appropriate HTTP status codes
     */
    private final UserAuthenticationEntryPoint userAuthenticationEntryPoint;

    /**
     * Entry point for denied access failures.
     */
    private final CustomAccessDeniedHandler accessDeniedHandler;

    /**
     * Filter for JWT token authentication.
     * This component:
     * - Validates JWT tokens in requests
     * - Extracts user information from tokens
     * - Sets up authentication context
     */

    @Autowired
    private @Lazy JwtAuthFilter jwtAuthFilter;

    /**
     * CORS configuration of the API, defined in {@link WebConfig}. Injected by
     * name: Spring MVC's HandlerMappingIntrospector is a CorsConfigurationSource too.
     */
    @Autowired
    @Qualifier("corsConfigurationSource")
    private CorsConfigurationSource corsConfigurationSource;

    /**
     * Configures the security filter chain with all necessary security settings.
     * This method:
     * - Sets up exception handling with custom entry point
     * - Configures JWT authentication filter
     * - Disables CSRF protection (not needed for stateless API)
     * - Sets session management policy to STATELESS (no HTTP session)
     * - Keeps the security context per request (never in the session)
     * - Configures CORS with allowed origins and methods
     * - Defines HTTP request authorization rules
     *
     * @param http The HttpSecurity object to configure
     * @return The configured SecurityFilterChain
     * @throws Exception if security configuration fails
     */

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        log.debug("Configuring SecurityFilterChain");
        http
                .exceptionHandling(customizer -> {
                    log.debug("Configuring exception handling with UserAuthenticationEntryPoint");
                    customizer
                            .authenticationEntryPoint(userAuthenticationEntryPoint)
                            .accessDeniedHandler(accessDeniedHandler);
                })
                .addFilterBefore(jwtAuthFilter, BasicAuthenticationFilter.class)
                .csrf(csrf -> {
                    log.debug("Disabling CSRF protection");
                    csrf.disable();
                })
                .sessionManagement(customizer -> {
                    // Every request is authenticated by its own JWT, and the Azure
                    // login passes a one-time code instead of using a session
                    customizer.sessionCreationPolicy(SessionCreationPolicy.STATELESS);
                })
                .securityContext(securityContext -> {
                    // Authentication comes from the JWT of each request only: keep the
                    // security context for the current request, never in the session,
                    // or the JSESSIONID cookie alone would authenticate later requests.
                    securityContext.securityContextRepository(new RequestAttributeSecurityContextRepository());
                })
                .cors(cors -> {
                    // Same configuration as the CORS filter: the corsConfigurationSource
                    // bean of WebConfig (origins from CORS_ALLOWED_ORIGINS)
                    log.debug("Configuring CORS");
                    cors.configurationSource(corsConfigurationSource);
                })
                .authorizeHttpRequests(requests -> {
                    log.debug("Configuring HTTP request authorization rules");
                    requests
                            .requestMatchers("/error").permitAll()
                            .requestMatchers(HttpMethod.POST, "/auth/login").permitAll()
                            .requestMatchers(HttpMethod.POST, "/auth/refresh").permitAll()
                            // Azure login (OAuth2Controller): browser redirects and the
                            // frontend taking the result, before any access token exists
                            .requestMatchers(HttpMethod.GET, "/oauth2/login/azure").permitAll()
                            .requestMatchers(HttpMethod.GET, "/oauth2/callback").permitAll()
                            .requestMatchers(HttpMethod.POST, "/oauth2/token").permitAll()
                            .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                            .anyRequest().authenticated();
                    log.debug("HTTP request authorization rules configured");
                });

        return http.build();
    }
}