package ch.sectioninformatique.template.template.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Tests the CORS configuration: the origins allowed to call the API come from
 * the {@code CORS_ALLOWED_ORIGINS} property (comma-separated), with the local
 * frontend dev servers as default. The same configuration applies to the CORS
 * filter and to the Spring Security filter chain.
 */
class CorsConfigTest {

    private static ResultActions preflight(MockMvc mockMvc, String origin) throws Exception {
        return mockMvc.perform(options("/items")
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"));
    }

    /** Without CORS_ALLOWED_ORIGINS, the local frontend dev servers are allowed. */
    @Nested
    @SpringBootTest
    @AutoConfigureMockMvc
    class DefaultOrigins {

        @Autowired
        private MockMvc mockMvc;

        @Test
        void preflight_fromLocalFrontend_isAllowed() throws Exception {
            preflight(mockMvc, "http://localhost:4000")
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4000"));
        }

        @Test
        void preflight_fromOtherOrigin_isRejected() throws Exception {
            preflight(mockMvc, "https://evil.example.com")
                    .andExpect(status().isForbidden());
        }
    }

    /** A blank CORS_ALLOWED_ORIGINS (variable absent from .env, passed by docker compose) uses the defaults. */
    @Nested
    @SpringBootTest(properties = "CORS_ALLOWED_ORIGINS=")
    @AutoConfigureMockMvc
    class BlankOrigins {

        @Autowired
        private MockMvc mockMvc;

        @Test
        void preflight_fromLocalFrontend_isAllowed() throws Exception {
            preflight(mockMvc, "http://localhost:4000")
                    .andExpect(status().isOk());
        }
    }

    /** With CORS_ALLOWED_ORIGINS set, only the listed origins are allowed. */
    @Nested
    @SpringBootTest(properties = "CORS_ALLOWED_ORIGINS=https://app.example.ch, https://admin.example.ch")
    @AutoConfigureMockMvc
    class ConfiguredOrigins {

        @Autowired
        private MockMvc mockMvc;

        @Test
        void preflight_fromConfiguredOrigins_isAllowed() throws Exception {
            preflight(mockMvc, "https://app.example.ch")
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://app.example.ch"));
            preflight(mockMvc, "https://admin.example.ch")
                    .andExpect(status().isOk());
        }

        @Test
        void preflight_fromDefaultOrigin_isRejected() throws Exception {
            preflight(mockMvc, "http://localhost:4000")
                    .andExpect(status().isForbidden());
        }
    }
}
