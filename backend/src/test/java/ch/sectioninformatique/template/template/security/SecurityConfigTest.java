package ch.sectioninformatique.template.template.security;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import ch.sectioninformatique.template.template.user.UserDto;
import ch.sectioninformatique.template.template.user.UserService;

/**
 * Tests the security configuration of the filter chain.
 */
@SpringBootTest
@AutoConfigureMockMvc
public class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserService userService;

    @Autowired
    private UserAuthenticationProvider userAuthenticationProvider;

    /**
     * The API is stateless: every request is authenticated by its own JWT, and
     * no HTTP session (JSESSIONID cookie) is ever created, so that a cookie can
     * never authenticate a request.
     */
    @Test
    public void authenticatedRequest_shouldNotCreateSession() throws Exception {
        UserDto user = userService.findByLogin("test.user@test.com");
        String token = userAuthenticationProvider.createToken(SpringAuthPermissions.grant(user));

        MvcResult result = mockMvc.perform(get("/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(cookie().doesNotExist("JSESSIONID"))
                .andReturn();
        assertNull(result.getRequest().getSession(false));

        // The next request without a token is not authenticated
        mockMvc.perform(get("/users/me"))
                .andExpect(status().isUnauthorized());
    }
}
