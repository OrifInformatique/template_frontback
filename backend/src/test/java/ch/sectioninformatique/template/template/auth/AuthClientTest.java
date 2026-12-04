package ch.sectioninformatique.template.template.auth;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.sun.net.httpserver.HttpServer;

import ch.sectioninformatique.template.template.auth.AuthExceptions.AuthCodeNotFoundException;
import ch.sectioninformatique.template.template.auth.AuthExceptions.InvalidCredentialsException;
import ch.sectioninformatique.template.template.auth.AuthExceptions.SpringAuthUnavailableException;
import ch.sectioninformatique.template.template.common.exceptions.AppMessageKeyException;
import ch.sectioninformatique.template.template.auth.AuthExceptions.LoginAlreadyExistsException;
import ch.sectioninformatique.template.template.auth.AuthExceptions.OAuth2AuthenticationException;
import ch.sectioninformatique.template.template.user.UserExceptions.UserDeletionException;
import ch.sectioninformatique.template.template.user.UserExceptions.UserUpdateException;

/**
 * Tests the requests {@link AuthClient} sends to spring-auth, against a local
 * HTTP server standing in for spring-auth. Controller tests mock AuthClient, so
 * they can't catch a wrong URL.
 */
public class AuthClientTest {

    private HttpServer server;

    /** Method and URI (raw, as sent on the wire) of the last request received */
    private final AtomicReference<String> lastMethod = new AtomicReference<>();
    private final AtomicReference<URI> lastUri = new AtomicReference<>();
    private final AtomicReference<String> lastAcceptLanguage = new AtomicReference<>();
    private final AtomicReference<String> lastBody = new AtomicReference<>();

    /** Next answer of the fake spring-auth: by default 204 No Content (successful delete) */
    private final AtomicInteger responseStatus = new AtomicInteger(204);
    private final AtomicReference<String> responseBody = new AtomicReference<>();

    /** Time the fake spring-auth waits before answering, in milliseconds */
    private final AtomicLong responseDelay = new AtomicLong(0);

    private AuthClient authClient;

    private void respond(int status, String body) {
        responseStatus.set(status);
        responseBody.set(body);
    }

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            lastMethod.set(exchange.getRequestMethod());
            lastUri.set(exchange.getRequestURI());
            lastAcceptLanguage.set(exchange.getRequestHeaders().getFirst("Accept-Language"));
            lastBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            try {
                Thread.sleep(responseDelay.get());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            String body = responseBody.get();
            if (body == null) {
                exchange.sendResponseHeaders(responseStatus.get(), -1);
            } else {
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(responseStatus.get(), bytes.length);
                exchange.getResponseBody().write(bytes);
            }
            exchange.close();
        });
        server.start();
        authClient = new AuthClient("http://localhost:" + server.getAddress().getPort());
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
        RequestContextHolder.resetRequestAttributes();
        LocaleContextHolder.resetLocaleContext();
    }

    /**
     * The "permanent" flag must be sent as a query parameter, not encoded in the
     * path (which spring-auth would read as an invalid user id "9?permanent=...").
     */
    @Test
    void deleteGlobalUser_shouldSendPermanentAsQueryParameter() {
        authClient.deleteGlobalUser("Bearer token", 9L, true).block();

        assertEquals("DELETE", lastMethod.get());
        assertEquals("/users/9", lastUri.get().getRawPath());
        assertEquals("permanent=true", lastUri.get().getRawQuery());
    }

    /**
     * The "lang" parameter of the current request is forwarded next to the
     * other query parameters.
     */
    @Test
    void deleteGlobalUser_withLangParameter_shouldForwardLangAsQueryParameter() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("lang", "en");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        authClient.deleteGlobalUser("Bearer token", 9L, false).block();

        assertEquals("/users/9", lastUri.get().getRawPath());
        assertEquals("permanent=false&lang=en", lastUri.get().getRawQuery());
    }

    /**
     * The auth code exchange sends the body expected by spring-auth's
     * POST /oauth2/token: {"userId", "code"}.
     */
    @Test
    void getTokenWithAuthCode_shouldSendUserIdAndCode() {
        respond(200, "{\"id\":9,\"login\":\"a@b.ch\",\"token\":\"t\",\"deleted\":false,\"mainRole\":\"USER\"}");

        authClient.getTokenWithAuthCode(AuthCodeDto.builder().userId(9L).code("abc").build()).block();

        assertEquals("POST", lastMethod.get());
        assertEquals("/oauth2/token", lastUri.get().getRawPath());
        assertEquals("{\"userId\":9,\"code\":\"abc\"}", lastBody.get());
    }

    // ==================== Error mapping ====================

    /**
     * A client error of spring-auth keeps its status (here 404), not a generic 400.
     */
    @Test
    void deleteGlobalUser_whenSpringAuthAnswers404_shouldKeep404() {
        respond(404, "{\"message\":\"User not found: 9\"}");

        UserDeletionException e = assertThrows(UserDeletionException.class,
                () -> authClient.deleteGlobalUser("Bearer token", 9L, false).block());

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
        assertArrayEquals(new Object[] { "User not found: 9" }, e.getMessageArgs());
    }

    /**
     * An error without body is still an error, not a successful deletion.
     */
    @Test
    void deleteGlobalUser_whenSpringAuthAnswersErrorWithoutBody_shouldFail() {
        respond(403, null);

        UserDeletionException e = assertThrows(UserDeletionException.class,
                () -> authClient.deleteGlobalUser("Bearer token", 9L, false).block());

        assertEquals(HttpStatus.FORBIDDEN, e.getStatus());
    }

    /**
     * A server error of spring-auth is answered 502 Bad Gateway.
     */
    @Test
    void updateUser_whenSpringAuthAnswers500_shouldAnswer502() {
        respond(500, "{\"message\":\"boom\"}");

        UserUpdateException e = assertThrows(UserUpdateException.class,
                () -> authClient.updateUser("Bearer token", 9L, Map.of("login", "x@test.com")).block());

        assertEquals(HttpStatus.BAD_GATEWAY, e.getStatus());
    }

    /**
     * A refused auth code exchange is an OAuth2 authentication failure (401),
     * not an unexpected 500.
     */
    @Test
    void getTokenWithAuthCode_whenSpringAuthAnswers400_shouldThrowOAuth2Failure() {
        respond(400, "{\"message\":\"Validation failed\"}");

        OAuth2AuthenticationException e = assertThrows(OAuth2AuthenticationException.class,
                () -> authClient.getTokenWithAuthCode(AuthCodeDto.builder().code("bogus").userId(2L).build()).block());

        assertEquals(HttpStatus.UNAUTHORIZED, e.getStatus());
    }

    /**
     * An unknown or expired auth code is answered 404.
     */
    @Test
    void getTokenWithAuthCode_whenSpringAuthAnswers404_shouldThrowAuthCodeNotFound() {
        respond(404, null);

        assertThrows(AuthCodeNotFoundException.class,
                () -> authClient.getTokenWithAuthCode(AuthCodeDto.builder().code("old").userId(2L).build()).block());
    }

    /**
     * A login already used in spring-auth (409) is a conflict, not a bad request.
     */
    @Test
    void register_whenSpringAuthAnswers409_shouldThrowLoginAlreadyExistsWith409() {
        respond(409, "{\"message\":\"Login already exists\"}");

        LoginAlreadyExistsException e = assertThrows(LoginAlreadyExistsException.class,
                () -> authClient.register("Bearer token", new RegisterDto("A", "B", "a@b.ch",
                        "Secure123@Pass".toCharArray(), null, null)).block());

        assertEquals(HttpStatus.CONFLICT, e.getStatus());
    }

    /**
     * Requests to spring-auth carry the language of the current request, so that
     * spring-auth's messages are in the same language as the backend's.
     */
    @Test
    void requests_shouldCarryTheLanguageOfTheCurrentRequest() {
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        authClient.deleteGlobalUser("Bearer token", 9L, false).block();
        assertEquals("en", lastAcceptLanguage.get());

        LocaleContextHolder.setLocale(Locale.FRENCH);
        authClient.deleteGlobalUser("Bearer token", 9L, false).block();
        assertEquals("fr", lastAcceptLanguage.get());
    }

    /**
     * Only a 401 of spring-auth means wrong credentials.
     */
    @Test
    void login_whenSpringAuthAnswers401_shouldThrowInvalidCredentials() {
        respond(401, "{\"message\":\"Invalid credentials\"}");

        assertThrows(InvalidCredentialsException.class,
                () -> authClient.login(new CredentialsDto("user@test.ch", "wrong".toCharArray())).block());
    }

    /**
     * A server error of spring-auth at login is not a credentials problem: it is
     * answered 502 Bad Gateway, with spring-auth's message.
     */
    @Test
    void login_whenSpringAuthAnswers500_shouldThrowBadGatewayNotInvalidCredentials() {
        respond(500, "{\"message\":\"Database unavailable\"}");

        AppMessageKeyException e = assertThrows(AppMessageKeyException.class,
                () -> authClient.login(new CredentialsDto("user@test.ch", "pwd".toCharArray())).block());

        assertEquals(HttpStatus.BAD_GATEWAY, e.getStatus());
        assertEquals("Database unavailable", e.getMessageKey());
    }

    /**
     * Credentials spring-auth refuses as invalid (400, e.g. too short a
     * password) are invalid credentials, without telling why.
     */
    @Test
    void login_whenSpringAuthAnswers400_shouldThrowInvalidCredentials() {
        respond(400, "{\"message\":\"Validation failed\"}");

        assertThrows(InvalidCredentialsException.class,
                () -> authClient.login(new CredentialsDto("user@test.ch", "short".toCharArray())).block());
    }

    /**
     * Another client error of spring-auth at login (e.g. too many requests)
     * keeps its status and message.
     */
    @Test
    void login_whenSpringAuthAnswers429_shouldKeep429() {
        respond(429, "{\"message\":\"Too many login attempts\"}");

        AppMessageKeyException e = assertThrows(AppMessageKeyException.class,
                () -> authClient.login(new CredentialsDto("user@test.ch", "password".toCharArray())).block());

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, e.getStatus());
        assertEquals("Too many login attempts", e.getMessageKey());
    }

    /**
     * A spring-auth that can't be reached is answered 503, not 500.
     */
    @Test
    void anyCall_whenSpringAuthIsUnreachable_shouldThrowSpringAuthUnavailable() {
        int port = server.getAddress().getPort();
        server.stop(0);
        AuthClient unreachable = new AuthClient("http://localhost:" + port);

        SpringAuthUnavailableException e = assertThrows(SpringAuthUnavailableException.class,
                () -> unreachable.deleteGlobalUser("Bearer token", 9L, false).block());

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, e.getStatus());
    }

    /**
     * A spring-auth that doesn't answer in time doesn't block the request:
     * it is answered 503 once the response timeout is over.
     */
    @Test
    void anyCall_whenSpringAuthAnswersTooLate_shouldThrowSpringAuthUnavailable() {
        responseDelay.set(2000);
        AuthClient impatient = new AuthClient("http://localhost:" + server.getAddress().getPort(),
                Duration.ofSeconds(1), Duration.ofMillis(300));

        long start = System.nanoTime();
        assertThrows(SpringAuthUnavailableException.class,
                () -> impatient.deleteGlobalUser("Bearer token", 9L, false).block());

        long elapsedMillis = (System.nanoTime() - start) / 1_000_000;
        assertTrue(elapsedMillis < 1500, "gave up after " + elapsedMillis + " ms, not after the 300 ms timeout");
    }
}
