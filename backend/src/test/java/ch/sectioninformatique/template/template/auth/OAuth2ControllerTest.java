package ch.sectioninformatique.template.template.auth;

import static org.mockito.ArgumentMatchers.any;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import ch.sectioninformatique.template.template.auth.AuthExceptions.AuthCodeNotFoundException;
import ch.sectioninformatique.template.template.user.UserDto;
import ch.sectioninformatique.template.template.user.UserService;
import reactor.core.publisher.Mono;

/**
 * Tests the Azure OAuth2 login endpoints (/oauth2), spring-auth being mocked.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class OAuth2ControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserService userService;

    @MockitoBean
    private AuthClient authClient;

    @Value("${AFTER_OAUTH2_LOGIN_FRONTEND_CALLBACK}")
    private String frontendCallback;

    /**
     * GET /oauth2/login/azure redirects to spring-auth's Azure login.
     */
    @Test
    public void loginWithAzure_shouldRedirectToSpringAuth() throws Exception {
        java.net.URI springAuthLogin = java.net.URI.create("http://spring-auth/oauth2/login/azure?redirectUrl=x");
        when(authClient.buildAzureLoginUri()).thenReturn(springAuthLogin);

        mockMvc.perform(get("/oauth2/login/azure"))
                .andExpect(status().isFound())
                .andExpect(header().string(HttpHeaders.LOCATION, springAuthLogin.toString()));
    }

    /**
     * GET /oauth2/callback passes spring-auth's one-time code on to the
     * frontend, without exchanging it and without creating a session.
     */
    @Test
    public void callback_shouldRedirectToFrontendWithCode() throws Exception {
        MvcResult result = mockMvc.perform(get("/oauth2/callback")
                        .param("authCode", "code-xyz")
                        .param("userId", "42"))
                .andExpect(status().isFound())
                .andExpect(header().string(HttpHeaders.LOCATION, frontendCallback + "?code=code-xyz&userId=42"))
                .andReturn();
        assertNull(result.getRequest().getSession(false));
        verify(authClient, never()).getTokenWithAuthCode(any(AuthCodeDto.class));
    }

    /**
     * POST /oauth2/token exchanges the code with spring-auth and returns the
     * logged user with its local roles, and spring-auth's refresh token cookie
     * unchanged.
     */
    @Test
    public void token_withValidCode_shouldReturnLoggedUser() throws Exception {
        UserDto user = userService.findByLogin("test.user@test.com");
        UserDto globalUser = UserDto.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .login(user.getLogin())
                .mainRole(user.getMainRole())
                .token("access-token")
                .build();
        String springAuthCookie = "refresh_token=refresh-123; Path=/auth/refresh; Max-Age=2592000; "
                + "Secure; HttpOnly; SameSite=None";
        AuthCodeDto expectedCode = AuthCodeDto.builder().code("code-xyz").userId(user.getId()).build();
        when(authClient.getTokenWithAuthCode(expectedCode))
                .thenReturn(Mono.just(ResponseEntity.ok()
                        .header(HttpHeaders.SET_COOKIE, springAuthCookie)
                        .body(globalUser)));

        mockMvc.perform(post("/oauth2/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"code-xyz\", \"userId\": " + user.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("test.user@test.com"))
                .andExpect(jsonPath("$.token").value("access-token"))
                // spring-auth's refresh token cookie, relayed unchanged
                .andExpect(cookie().value("refresh_token", "refresh-123"))
                .andExpect(cookie().path("refresh_token", "/auth/refresh"))
                .andExpect(cookie().maxAge("refresh_token", 2592000))
                .andExpect(cookie().secure("refresh_token", true))
                .andExpect(cookie().httpOnly("refresh_token", true))
                .andExpect(cookie().sameSite("refresh_token", "None"))
                .andExpect(cookie().doesNotExist("JSESSIONID"));
    }

    /**
     * POST /oauth2/token with a code spring-auth doesn't know (unknown, expired
     * or already used): 404.
     */
    @Test
    public void token_withUsedCode_shouldReturn404() throws Exception {
        when(authClient.getTokenWithAuthCode(any(AuthCodeDto.class)))
                .thenReturn(Mono.error(new AuthCodeNotFoundException()));

        mockMvc.perform(post("/oauth2/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"code-xyz\", \"userId\": 42}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").exists());
    }

    /**
     * POST /oauth2/token without the code or the user id: 400 with the field
     * errors, spring-auth is not called.
     */
    @Test
    public void token_withoutCode_shouldReturn400() throws Exception {
        mockMvc.perform(post("/oauth2/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.code").exists())
                .andExpect(jsonPath("$.fieldErrors.userId").exists());
        verify(authClient, never()).getTokenWithAuthCode(any(AuthCodeDto.class));
    }
}
