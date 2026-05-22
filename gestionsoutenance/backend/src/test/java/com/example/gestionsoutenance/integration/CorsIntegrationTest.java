package com.example.gestionsoutenance.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CORS integration tests verifying that the Spring Security CORS configuration
 * correctly allows requests from the allowed origin ({@code http://localhost:4200})
 * and rejects (or does not echo) requests from unlisted origins.
 *
 * <p>Uses MockMvc (via {@link AutoConfigureMockMvc}) so that response headers can
 * be inspected directly without the overhead of a real HTTP client.
 *
 * <p>Extends {@link IntegrationTestBase} to reuse the H2 test profile and the
 * database-reset {@code @BeforeEach} hook.
 */
@AutoConfigureMockMvc
class CorsIntegrationTest extends IntegrationTestBase {

    private static final String ALLOWED_ORIGIN = "http://localhost:4200";
    private static final String EVIL_ORIGIN    = "http://evil.com";

    /** The endpoint used for all CORS checks — it is publicly accessible (no auth required). */
    private static final String LOGIN_PATH = "/api/v1/auth/login";

    @Autowired
    private MockMvc mockMvc;

    // ── Test 1: OPTIONS preflight from allowed origin ─────────────────────────

    /**
     * An OPTIONS preflight request from {@code http://localhost:4200} must receive
     * {@code Access-Control-Allow-Origin: http://localhost:4200} in the response.
     */
    @Test
    void preflight_fromAllowedOrigin_returnsCorrectCorsHeader() throws Exception {
        mockMvc.perform(options(LOGIN_PATH)
                        .header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
                        ALLOWED_ORIGIN));
    }

    // ── Test 2: OPTIONS preflight from unlisted origin ────────────────────────

    /**
     * An OPTIONS preflight request from {@code http://evil.com} must NOT receive
     * {@code Access-Control-Allow-Origin: http://evil.com} in the response.
     * Spring Security's CORS filter either omits the header entirely or sets it
     * to the allowed origin — it must never echo back an unlisted origin.
     */
    @Test
    void preflight_fromUnlistedOrigin_doesNotEchoOriginHeader() throws Exception {
        mockMvc.perform(options(LOGIN_PATH)
                        .header(HttpHeaders.ORIGIN, EVIL_ORIGIN)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Content-Type"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    // ── Test 3: Regular GET request from allowed origin ──────────────────────

    /**
     * A regular GET request with {@code Origin: http://localhost:4200} must receive
     * the {@code Access-Control-Allow-Origin} header in the response, confirming
     * that CORS headers are applied to non-preflight requests as well.
     *
     * <p>The GET request is sent to {@code /api/v1/auth/login} which returns 405
     * (Method Not Allowed) for GET, but the CORS filter runs before the dispatcher
     * and still adds the CORS headers.
     */
    @Test
    void regularRequest_fromAllowedOrigin_receivesCorsHeader() throws Exception {
        mockMvc.perform(get(LOGIN_PATH)
                        .header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN))
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
                        ALLOWED_ORIGIN));
    }
}
