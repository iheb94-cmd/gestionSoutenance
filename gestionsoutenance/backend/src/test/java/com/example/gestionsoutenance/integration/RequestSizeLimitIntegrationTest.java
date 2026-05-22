package com.example.gestionsoutenance.integration;

import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.entity.mime.MultipartEntityBuilder;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpHeaders;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test verifying that the application enforces the multipart
 * request size limit and returns HTTP 413 (Payload Too Large).
 *
 * <p>This test overrides the multipart limit to 1 KB so that a small (2 KB)
 * payload can be used instead of a full 11 MB body.  This avoids the TCP-level
 * connection-reset issue that occurs when Tomcat's {@code maxPostSize} rejects
 * the request before the response can be written.
 *
 * <p>The {@code Expect: 100-continue} header is used so that the server can
 * reject the request with 413 before the client sends the body, allowing the
 * response to be read cleanly.
 *
 * <p>The {@link com.example.gestionsoutenance.exception.GlobalExceptionHandler}
 * maps {@code MaxUploadSizeExceededException} to HTTP 413.
 *
 * <p>Extends {@link IntegrationTestBase} to reuse the H2 test profile and the
 * database-reset {@code @BeforeEach} hook.
 */
@TestPropertySource(properties = {
        // Override the multipart limit to 1 KB for this test so we can use a
        // small payload instead of a full 11 MB body.
        "spring.servlet.multipart.max-request-size=1KB",
        "spring.servlet.multipart.max-file-size=1KB",
        // Disable Tomcat's TCP-level form-post limit so that Spring's multipart
        // resolver receives the body and throws MaxUploadSizeExceededException,
        // which the GlobalExceptionHandler maps to HTTP 413.
        "server.tomcat.max-http-form-post-size=-1"
})
class RequestSizeLimitIntegrationTest extends IntegrationTestBase {

    /** 2 KB — above the overridden 1 KB limit but small enough to avoid TCP issues. */
    private static final int OVERSIZED_BYTES = 2 * 1024;

    /**
     * Public endpoint used as the POST target.  {@code /api/v1/auth/register}
     * is accessible without authentication, which keeps the test focused solely
     * on the size-limit behaviour rather than auth concerns.
     */
    private static final String REGISTER_PATH = "/api/v1/auth/register";

    /**
     * POSTing a multipart request whose total body exceeds the configured limit
     * must return HTTP 413 (Payload Too Large).
     *
     * <p>The {@code Expect: 100-continue} header is sent so that the server can
     * reject the request before the client sends the body, allowing the 413
     * response to be read cleanly without a connection reset.
     */
    @Test
    void post_multipartRequestExceedingLimit_returns413() throws Exception {
        // Build a 2 KB byte array (zero-filled — content does not matter)
        byte[] oversizedContent = new byte[OVERSIZED_BYTES];

        // Build the multipart entity with Apache HttpClient 5
        var multipartEntity = MultipartEntityBuilder.create()
                .addBinaryBody(
                        "file",
                        oversizedContent,
                        ContentType.APPLICATION_OCTET_STREAM,
                        "large-file.bin")
                .build();

        HttpPost request = new HttpPost(url(REGISTER_PATH));
        request.setEntity(multipartEntity);
        // Use Expect: 100-continue so the server can reject before the client
        // sends the body — this allows reading the 413 response cleanly.
        request.setHeader(HttpHeaders.EXPECT, "100-continue");

        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            int statusCode = httpClient.execute(request, ClassicHttpResponse::getCode);

            assertThat(statusCode)
                    .as("A multipart request exceeding the configured size limit must be rejected with HTTP 413")
                    .isEqualTo(413);
        }
    }
}
