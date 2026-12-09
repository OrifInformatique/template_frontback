package ch.sectioninformatique.template.template.auth;

import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.beans.factory.annotation.Autowired;
import io.netty.channel.ChannelOption;
import reactor.netty.http.client.HttpClient;

import ch.sectioninformatique.template.template.common.exceptions.AppException;
import ch.sectioninformatique.template.template.common.exceptions.AppMessageKeyException;
import ch.sectioninformatique.template.template.auth.AuthExceptions.AuthCodeNotFoundException;
import ch.sectioninformatique.template.template.auth.AuthExceptions.InvalidCredentialsException;
import ch.sectioninformatique.template.template.auth.AuthExceptions.OAuth2AuthenticationException;
import ch.sectioninformatique.template.template.auth.AuthExceptions.PasswordUpdateFailedException;
import ch.sectioninformatique.template.template.auth.AuthExceptions.RegistrationFailedException;
import ch.sectioninformatique.template.template.auth.AuthExceptions.LoginAlreadyExistsException;
import ch.sectioninformatique.template.template.auth.AuthExceptions.UserNotFoundException;
import ch.sectioninformatique.template.template.auth.AuthExceptions.SpringAuthUnavailableException;
import ch.sectioninformatique.template.template.security.MainRoleEnum;
import ch.sectioninformatique.template.template.security.SecurityExceptions.InvalidRefreshTokenException;
import ch.sectioninformatique.template.template.user.UserExceptions.UserDeletionException;
import ch.sectioninformatique.template.template.user.UserExceptions.UserUpdateException;
import ch.sectioninformatique.template.template.user.UserDto;
import jakarta.validation.Valid;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.time.Duration;
import java.util.Collections;
import java.util.Map;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.util.UriBuilder;

/**
 * Client service for authentication operations.
 * This service provides methods to interact with the spring-auth application's
 * endpoints,
 * including login and registration functionalities.
 * It uses WebClient to perform HTTP requests and handle responses reactively.
 * Error responses are propagated as message keys so the API can localize messages.
 */
@Service
@Validated
@SuppressWarnings("null")
public class AuthClient {

        /** WebClient instance for making HTTP requests */
        private final WebClient webClient;

        /** Default maximum time to open a connection to spring-auth */
        private static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(5);

        /** Default maximum time to wait for spring-auth's response */
        private static final Duration DEFAULT_RESPONSE_TIMEOUT = Duration.ofSeconds(10);

        /** Url for spring-auth azure login endpoint */
        @Value("${AZURE_LOGIN_URL}")
        private String azureLoginUrl;

        /** Url for spring-auth callback after oauth2 login success */
        @Value("${AFTER_OAUTH2_LOGIN_URL}")
        private String afterOauth2LoginUrl;

        /**
         * Constructor to initialize the WebClient.
         *
         * Every request to spring-auth carries the language of the current request
         * (Accept-Language), so that spring-auth's messages, often included in this
         * backend's error messages, are in the same language.
         */
        public AuthClient(@Value("${SPRING_AUTH_URL}") String authUrl) {
                this(authUrl, DEFAULT_CONNECT_TIMEOUT, DEFAULT_RESPONSE_TIMEOUT);
        }

        /**
         * Constructor to initialize the WebClient, with the timeouts of the calls
         * to spring-auth: without them, a spring-auth that doesn't answer would
         * block the request (and its server thread) forever. A spring-auth that
         * can't be reached or doesn't answer in time raises a
         * {@link SpringAuthUnavailableException} (503).
         *
         * @param authUrl         base URL of spring-auth
         * @param connectTimeout  maximum time to open the connection
         * @param responseTimeout maximum time to wait for the response
         */
        @Autowired
        public AuthClient(@Value("${SPRING_AUTH_URL}") String authUrl,
                        @Value("${SPRING_AUTH_CONNECT_TIMEOUT:5s}") Duration connectTimeout,
                        @Value("${SPRING_AUTH_RESPONSE_TIMEOUT:10s}") Duration responseTimeout) {
                HttpClient httpClient = HttpClient.create()
                                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, (int) connectTimeout.toMillis())
                                .responseTimeout(responseTimeout);
                this.webClient = WebClient.builder()
                                .baseUrl(authUrl)
                                .clientConnector(new ReactorClientHttpConnector(httpClient))
                                .filter(springAuthUnavailable())
                                .filter(acceptLanguageOfCurrentRequest())
                                .build();
        }

        /**
         * Adds the Accept-Language header to the requests to spring-auth: the locale
         * resolved for the current request (lang parameter, otherwise the
         * Accept-Language header of the client), unless the request already has one.
         *
         * @return the filter adding the header
         */
        /**
         * Turns the failure to reach spring-auth (connection refused or timed out,
         * no response in time) into a {@link SpringAuthUnavailableException}.
         */
        private static ExchangeFilterFunction springAuthUnavailable() {
                return (request, next) -> next.exchange(request)
                                .onErrorMap(WebClientRequestException.class, e -> {
                                        log.error("spring-auth unavailable ({} {}): {}", request.method(),
                                                        request.url().getPath(), e.getMessage());
                                        return new SpringAuthUnavailableException();
                                });
        }

        private static ExchangeFilterFunction acceptLanguageOfCurrentRequest() {
                return (request, next) -> {
                        if (request.headers().containsHeader(HttpHeaders.ACCEPT_LANGUAGE)) {
                                return next.exchange(request);
                        }
                        String language = LocaleContextHolder.getLocale().toLanguageTag();
                        return next.exchange(ClientRequest.from(request)
                                        .header(HttpHeaders.ACCEPT_LANGUAGE, language)
                                        .build());
                };
        }

        // Logger for debugging and monitoring the authentication flow.
        private static final Logger log = LoggerFactory.getLogger(AuthClient.class);

        /**
         * Helper method to build URIs with an optional "lang" query parameter based on the current request context.
         * @param path the path to append to the base URI for the authentication provider
         * @return a Function that takes a UriBuilder and returns a URI with the optional "lang" parameter if it exists in the current request
         */
        private Function<UriBuilder, URI> uriWithOptionalLang(String path) {
                return uriWithOptionalLang(path, Map.of());
        }

        /**
         * Helper method to build URIs with query parameters and an optional "lang"
         * query parameter based on the current request context.
         * Query parameters must be given here, never in the path: the path is
         * encoded as a path, so a "?" in it would be sent as "%3F".
         * @param path        the path to append to the base URI for the authentication provider
         * @param queryParams the query parameters to add to the URI
         * @return a Function that takes a UriBuilder and returns a URI with the query
         *         parameters, and the optional "lang" parameter if it exists in the current request
         */
        private Function<UriBuilder, URI> uriWithOptionalLang(String path, Map<String, ?> queryParams) {
                return uriBuilder -> {
                        UriBuilder builder = uriBuilder.path(path);
                        queryParams.forEach(builder::queryParam);
                        String lang = getCurrentLangParameter();
                        if (lang != null && !lang.isBlank()) {
                                builder.queryParam("lang", lang);
                        }
                        return builder.build();
                };
        }

        /**
         * Retrieves the "lang" query parameter from the current HTTP request, if available.
         * @return the "lang" parameter value or null if not present
         */
        private String getCurrentLangParameter() {
                RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
                if (attributes instanceof ServletRequestAttributes servletAttributes) {
                        return servletAttributes.getRequest().getParameter("lang");
                }
                return null;
        }

        /**
         * Status to answer for an error status of spring-auth: the same one for a
         * client error (404, 403, 409...), 502 Bad Gateway for a server error,
         * which is not the caller's fault but spring-auth's.
         * @param status the error status answered by spring-auth
         * @return the status to answer to the caller
         */
        private static HttpStatus springAuthStatus(HttpStatusCode status) {
                HttpStatus resolved = HttpStatus.resolve(status.value());
                return resolved != null && resolved.is4xxClientError() ? resolved : HttpStatus.BAD_GATEWAY;
        }

        /**
         * Message of an error response of spring-auth. Never empty: an error
         * response without (readable) body yields its status instead, so that
         * the error is not mistaken for a success.
         * @param response the error response of spring-auth
         * @return the error message
         */
        private static Mono<String> errorMessage(ClientResponse response) {
                String fallback = response.statusCode().toString();
                // Read as a generic map: only "message" is needed, whatever the
                // other fields of the body (spring-auth sends an ErrorResponse)
                return response.bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() { })
                                .mapNotNull(body -> body.get("message") instanceof String message ? message : null)
                                .onErrorResume(e -> Mono.empty())
                                .defaultIfEmpty(fallback);
        }

        /**
         * Performs classic user login by sending credentials to the authentication provider.
         * 
         * @param credentialsDto The CredentialsDto containing user login data
         * @return A Mono<ResponseEntity<UserDto>> containing the authentication response
         *         (e.g., token or status message)
         */
        public Mono<ResponseEntity<UserDto>> login(@Valid CredentialsDto credentialsDto) {

                return webClient.post()
                                .uri(uriWithOptionalLang("/auth/login")) // classic login endpoint path in authentication provider
                                .contentType(MediaType.APPLICATION_JSON)
                                .bodyValue(credentialsDto)
                                .exchangeToMono(response -> {
                                        if (response.statusCode().isError()) {
                                                return errorMessage(response)
                                                                .flatMap(message -> {
                                                                        HttpStatusCode status = response.statusCode();
                                                                        // 401: wrong credentials; 400: credentials that
                                                                        // can't be valid (e.g. too short a password)
                                                                        if (status.isSameCodeAs(HttpStatus.UNAUTHORIZED)
                                                                                        || status.isSameCodeAs(HttpStatus.BAD_REQUEST)) {
                                                                                return Mono.error(new InvalidCredentialsException());
                                                                        }
                                                                        if (status.isSameCodeAs(HttpStatus.NOT_FOUND)) {
                                                                                return Mono.error(new UserNotFoundException());
                                                                        }
                                                                        // Any other error (refused, too many requests,
                                                                        // spring-auth failure...) is not a credentials problem: pass
                                                                        // spring-auth's message on, 4xx kept, else 502
                                                                        return Mono.error(new AppMessageKeyException(
                                                                                        springAuthStatus(status), message));
                                                                });
                                        }

                                        // Extract response body
                                        Mono<UserDto> bodyMono = response.bodyToMono(UserDto.class);

                                        // Extract Set-Cookie header and include it in the response if present
                                        return bodyMono.map(userDto -> {
                                                ResponseEntity.BodyBuilder builder = ResponseEntity.ok();

                                                // Extract refresh_token cookie directly in the lambda
                                                response.headers().asHttpHeaders()
                                                                .getOrDefault(HttpHeaders.SET_COOKIE,
                                                                              Collections.emptyList())
                                                                .stream()
                                                                .filter(cookie -> cookie.startsWith("refresh_token="))
                                                                .findFirst()
                                                                .ifPresent(cookie -> builder.header(
                                                                                HttpHeaders.SET_COOKIE, cookie));
                                                return builder.body(userDto);
                                        });
                                });
        }

        /**
         * Build the URI for the spring-auth OAuth2 login endpoint with Azure,
         * including a callback url in the query parameter.
         * 
         * @return The built URI for spring-auth OAuth2 login endpoint with Azure.
         */
        public URI buildAzureLoginUri() {
                var builder = org.springframework.web.util.UriComponentsBuilder.fromUriString(azureLoginUrl);

                String lang = getCurrentLangParameter();
                if (lang != null && !lang.isBlank()) {
                        builder.queryParam("lang", lang);
                }

                // After successful login, spring-auth has to redirect to our callback endpoint
                builder.queryParam("redirectUrl", afterOauth2LoginUrl);

                return builder.build().toUri();
        }

        /**
         * Performs user registration by sending user details to the authentication provider.
         * 
         * @param user The SignUpDto containing user registration data
         * @return A Mono<ResponseEntity<UserDto>> containing the registration response
         *         (e.g., token or status message)
         */
        public Mono<ResponseEntity<UserDto>> register(String token, RegisterDto user) {

                return webClient.post()
                                .uri(uriWithOptionalLang("/users")) // the registration endpoint path in authentication provider
                                .header(HttpHeaders.AUTHORIZATION, token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .bodyValue(user)
                                .exchangeToMono(response -> {
                                        if (response.statusCode().isError()) {
                                                return errorMessage(response)
                                                                .flatMap(message -> {
                                                                        if (response.statusCode().isSameCodeAs(
                                                                                        HttpStatus.CONFLICT)) {
                                                                                return Mono.error(
                                                                                                new LoginAlreadyExistsException(
                                                                                                                message));
                                                                        }
                                                                        return Mono.error(
                                                                                        new RegistrationFailedException(
                                                                                                        message));
                                                                });
                                        }

                                        // Extract response body
                                        Mono<UserDto> bodyMono = response.bodyToMono(UserDto.class);

                                        return bodyMono.map(userDto -> {
                                                ResponseEntity.BodyBuilder builder = ResponseEntity.ok();

                                                // Extract refresh_token cookie directly in the lambda
                                                response.headers().asHttpHeaders()
                                                                .getOrDefault(HttpHeaders.SET_COOKIE,
                                                                                Collections.emptyList())
                                                                .stream()
                                                                .filter(cookie -> cookie.startsWith("refresh_token="))
                                                                .findFirst()
                                                                .ifPresent(cookie -> builder.header(
                                                                                HttpHeaders.SET_COOKIE, cookie));
                                                return builder.body(userDto);
                                        });
                                });
        }

        /**
         * Call the authentication provider to refresh the access token using a refresh
         * token
         * 
         * @param refreshToken The refresh token cookie value
         * @return A Mono<ResponseEntity<TokenResponseDto>> containing the new access token
         */
        public Mono<ResponseEntity<TokenResponseDto>> refreshLogin(String refreshToken) {
                return webClient.post()
                                .uri(uriWithOptionalLang("/auth/refresh")) // the refresh token endpoint path in authentication provider
                                .cookie("refresh_token", refreshToken)
                                .exchangeToMono(response -> {
                                        if (response.statusCode().isError()) {
                                                return errorMessage(response)
                                                                .flatMap(message -> Mono.error(
                                                                                new InvalidRefreshTokenException(
                                                                                                message)));
                                        }

                                        Mono<TokenResponseDto> bodyMono = response.bodyToMono(TokenResponseDto.class);

                                        return bodyMono.map(tokenDto -> {
                                                ResponseEntity.BodyBuilder builder = ResponseEntity.ok();

                                                response.headers().asHttpHeaders()
                                                                .getOrDefault(HttpHeaders.SET_COOKIE,
                                                                                Collections.emptyList())
                                                                .forEach(cookie -> builder.header(
                                                                                HttpHeaders.SET_COOKIE, cookie));

                                                return builder.body(tokenDto);
                                        });
                                });
        }

        /**
         * Updates user's password by sending the new password to the authentication
         * provider.
         * 
         * @param token             The access token
         * @param passwordUpdateDto The PasswordUpdateDto containing the old and new
         *                          passwords
         * @return A Mono<ResponseEntity<Void>> completing with the bodiless
         *         response (204 No Content) of the authentication provider
         */
        public Mono<ResponseEntity<Void>> updatePassword(String token,
                        PasswordUpdateDto passwordUpdateDto) {
                return webClient.put()
                                .uri(uriWithOptionalLang("/users/me/password")) // own password update endpoint in authentication provider
                                .contentType(MediaType.APPLICATION_JSON)
                                .header(HttpHeaders.AUTHORIZATION, token)
                                .bodyValue(passwordUpdateDto)
                                .retrieve()
                                .onStatus(HttpStatusCode::isError,
                                                response -> errorMessage(response)
                                                                .flatMap(message -> Mono.error(
                                                                                new PasswordUpdateFailedException(
                                                                                                message))))
                                .toBodilessEntity();
        }

        /**
         * Logs out the authenticated user: spring-auth revokes its refresh token
         * and answers 204 No Content with a Set-Cookie header expiring the
         * refresh token cookie, which is passed on.
         *
         * @param token The access token
         * @return A Mono<ResponseEntity<Void>> carrying the expiring refresh token
         *         cookie of spring-auth, if any
         */
        public Mono<ResponseEntity<Void>> logout(String token) {
                return webClient.post()
                                .uri(uriWithOptionalLang("/auth/logout")) // the logout endpoint path in authentication provider
                                .header(HttpHeaders.AUTHORIZATION, token)
                                .exchangeToMono(response -> {
                                        if (response.statusCode().isError()) {
                                                return errorMessage(response)
                                                                .flatMap(message -> Mono.error(new AppMessageKeyException(
                                                                                HttpStatus.resolve(response
                                                                                                .statusCode()
                                                                                                .value()),
                                                                                message)));
                                        }

                                        ResponseEntity.HeadersBuilder<?> builder = ResponseEntity.noContent();
                                        // Pass on the expiring refresh_token cookie
                                        response.headers().asHttpHeaders()
                                                        .getOrDefault(HttpHeaders.SET_COOKIE, Collections.emptyList())
                                                        .stream()
                                                        .filter(cookie -> cookie.startsWith("refresh_token="))
                                                        .findFirst()
                                                        .ifPresent(cookie -> builder.header(HttpHeaders.SET_COOKIE, cookie));
                                        return response.releaseBody().then(Mono.just(builder.<Void>build()));
                                });
        }

        /**
         * deletes a user by sending a delete request to the authentication
         * provider.
         * 
         * @param token  The access token
         * @param userId The ID of the user to delete
         * @param permanent control the type of delete (soft = false, hard = true)
         * @return A Mono<ResponseEntity<Void>> completing with the bodiless
         *         response (204 No Content) of the authentication provider
         */
        public Mono<ResponseEntity<Void>> deleteGlobalUser(String token, Long userId, boolean permanent) {
                return webClient.delete()
                                .uri(uriWithOptionalLang("/users/" + userId, Map.of("permanent", permanent)))
                                .header(HttpHeaders.AUTHORIZATION, token)
                                .retrieve()
                                .onStatus(status -> status.value() >= 400,
                                                response -> errorMessage(response)
                                                                .flatMap(message -> Mono.error(new UserDeletionException(
                                                                                springAuthStatus(response.statusCode()),
                                                                                message))))
                                .toBodilessEntity();
        }

        /**
         * Restores a soft-deleted user by sending a restore request to the
         * authentication provider.
         * Restoring a global user that was not soft-deleted is not an error:
         * spring-auth answers 404 Not Found when no soft-deleted user has this id
         * (e.g. the user was only deleted locally), which is treated here as
         * "nothing to restore globally".
         *
         * @param token     The access token
         * @param userId The id of the user to restore
         * @return A Mono<ResponseEntity<Void>> completing once the global user is
         *         restored, or was not soft-deleted
         * @throws UserUpdateException if the authentication service returns
         *                             another error status
         */
        public Mono<ResponseEntity<Void>> restoreGlobalUser(String token, Long userId) {
                return webClient.post()
                                .uri(uriWithOptionalLang("/users/" + userId + "/restore")) // restore user endpoint path in authentication provider
                                .header(HttpHeaders.AUTHORIZATION, token)
                                .retrieve()
                                .onStatus(status -> status.value() >= 400
                                                && !status.isSameCodeAs(HttpStatus.NOT_FOUND),
                                                response -> errorMessage(response)
                                                                .flatMap(message -> Mono.error(new UserUpdateException(
                                                                                springAuthStatus(response.statusCode()),
                                                                                message))))
                                .toBodilessEntity()
                                // Not soft-deleted globally: nothing to restore on spring-auth side
                                .onErrorResume(WebClientResponseException.NotFound.class,
                                                e -> Mono.just(ResponseEntity.noContent().build()));
        }

        /**
         * Changes the global main role of a user by sending a PUT request to the
         * authentication service ({@code PUT /users/{id}/role}).
         * spring-auth owns the main roles: it checks that the actor may manage both
         * the current and the new role, and refuses to change the actor's own role.
         *
         * @param token   the authorization token (Bearer token) to authenticate the
         *                request
         * @param userId  the ID of the user whose main role changes
         * @param newRole the new main role of the user
         * @return a Mono containing the ResponseEntity with the updated global user
         * @throws AppException if the authentication service returns an error status
         *                      (4xx or 5xx)
         */
        public Mono<ResponseEntity<UserDto>> changeMainRole(String token, Long userId, MainRoleEnum newRole) {
                return webClient.put()
                                .uri(uriWithOptionalLang("/users/" + userId + "/role"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .header(HttpHeaders.AUTHORIZATION, token)
                                .bodyValue(Map.of("role", newRole.name()))
                                .retrieve()
                                // Convert error responses (4xx and 5xx) into AppException
                                .onStatus(status -> status.value() >= 400,
                                                response -> errorMessage(response)
                                                                .flatMap(message -> Mono.error(
                                                                                new AppMessageKeyException(
                                                                                                HttpStatus.resolve(
                                                                                                                response.statusCode()
                                                                                                                                .value()),
                                                                                                message))))
                                .toEntity(UserDto.class);
        }

        /**
         * Retrieves the access and refresh tokens using the provided temporary authentication code.
         * 
         * @param authCodeDto The DTO containing the authentication code.
         * @return A Mono emitting the ResponseEntity with the user details, including tokens
         */
        public Mono<ResponseEntity<UserDto>> getTokenWithAuthCode(AuthCodeDto authCodeDto){
                return webClient.post()
                .uri(uriWithOptionalLang("/oauth2/token"))
                .bodyValue(authCodeDto)
                .exchangeToMono(response ->{
                        if(response.statusCode().isError()){
                                // Unknown or expired code: 404; any other error (e.g. invalid
                                // request, code/user mismatch): the OAuth2 login failed, 401
                                if(response.statusCode().isSameCodeAs(HttpStatus.NOT_FOUND)){
                                        return response.releaseBody()
                                                .then(Mono.error(new AuthCodeNotFoundException()));
                                }
                                return errorMessage(response)
                                        .flatMap(message -> Mono.error(new OAuth2AuthenticationException(message)));
                        }

                        //Extract the body
                        Mono<UserDto> bodyMono = response.bodyToMono(UserDto.class);
                        return bodyMono.map(userDto ->{
                                ResponseEntity.BodyBuilder builder = ResponseEntity.ok();

                                // Extract refresh_token cookie directly in the lambda
                                response.headers().asHttpHeaders()
                                        .getOrDefault(HttpHeaders.SET_COOKIE,
                                                        Collections.emptyList())
                                        .stream()
                                        .filter(cookie -> cookie.startsWith("refresh_token="))
                                        .findFirst()
                                        .ifPresent(cookie -> builder.header(
                                                        HttpHeaders.SET_COOKIE, cookie));
                                return builder.body(userDto);
                        });
                });
        }

        /**
         * Updates the profile (first name, last name, login) of a user in the
         * authentication service. The main role is changed separately
         * ({@link #changeMainRole}).
         *
         * @param token   the access token
         * @param userId  the ID of the user to update
         * @param profile the new profile fields
         * @return a Mono containing the ResponseEntity with the updated global user
         * @throws UserUpdateException if the authentication service returns an error status
         */
        public Mono<ResponseEntity<UserDto>> updateUser(String token, Long userId, Map<String, String> profile) {
                return webClient.put()
                                .uri(uriWithOptionalLang("/users/" + userId))
                                .contentType(MediaType.APPLICATION_JSON)
                                .header(HttpHeaders.AUTHORIZATION, token)
                                .bodyValue(profile)
                                .retrieve()
                                .onStatus(status -> status.value() >= 400,
                                                response -> errorMessage(response)
                                                                .flatMap(message -> Mono.error(new UserUpdateException(
                                                                                springAuthStatus(response.statusCode()),
                                                                                message))))
                                .toEntity(UserDto.class);
        }
}
