package org.sakaiproject.certifyme.impl;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.extern.slf4j.Slf4j;

import org.sakaiproject.certifyme.api.CertifyMeApiException;
import org.sakaiproject.certifyme.api.CertifyMeAuthenticationException;
import org.sakaiproject.certifyme.api.CertifyMeConnectionException;
import org.sakaiproject.certifyme.api.CertifyMeNotConfiguredException;
import org.sakaiproject.certifyme.api.CertifyMeNotFoundException;
import org.sakaiproject.certifyme.api.CertifyMeRateLimitException;
import org.sakaiproject.certifyme.api.CertifyMeServer;
import org.sakaiproject.certifyme.api.CertifyMeServerException;
import org.sakaiproject.certifyme.api.CertifyMeValidationException;

/**
 * Java port of the Open edX plugin's {@code api.py} - same proven,
 * live-tested CertifyMe contract:
 * <ul>
 *   <li>Single endpoint, the regional server's {@code /api/v2/credential}
 *       (the generic {@code my.certifyme.online} host from CertifyMe's public
 *       docs consistently 500'd in live testing - the regional host is the
 *       one confirmed to actually work).</li>
 *   <li>Auth is the raw API token in the {@code Authorization} header, no
 *       {@code Bearer} prefix.</li>
 *   <li>{@code template_ID} must be sent as a JSON number, not a string.</li>
 *   <li>A real successful call returns {@code credential_UID} and
 *       {@code credential_url} - confirmed live, not assumed.</li>
 * </ul>
 * Real issuance calls have been observed taking ~20 seconds (CertifyMe
 * appears to generate/upload the credential image before responding), so
 * callers must configure a generous timeout - the Open edX plugin's default
 * of 10s proved too aggressive and was raised to 30s after live testing.
 */
@Slf4j
public class CertifyMeApiClient {

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String endpoint;
    private final String apiToken;
    private final Duration timeout;
    private final int maxRetries;

    public CertifyMeApiClient(String serverKey, String apiToken, int timeoutSeconds, int maxRetries) {
        if (apiToken == null || apiToken.isBlank()) {
            throw new CertifyMeNotConfiguredException("CertifyMe is not configured yet: an API token is required.");
        }
        this.endpoint = CertifyMeServer.fromKey(serverKey).getEndpoint();
        this.apiToken = apiToken;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
        this.maxRetries = maxRetries;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(this.timeout)
                .build();
    }

    /**
     * Issues a CertifyMe credential. Returns the parsed JSON response body,
     * confirmed (via a real successful call) to include at least
     * {@code credential_UID} and {@code credential_url}/{@code credential_customURL}.
     */
    public Map<String, Object> issueCredential(String name, String email, String templateId, String text,
            String verifyMode, String verifyCode, String licenseNumber, Map<String, String> customFields) {

        Map<String, Object> payload = new HashMap<>();
        payload.put("name", name);
        payload.put("email", email);
        payload.put("template_ID", toNumberIfPossible(templateId));
        payload.put("text", text == null ? "" : text);
        payload.put("verify_mode", (verifyMode == null || verifyMode.isBlank()) ? "None" : verifyMode);
        if (verifyCode != null && !verifyCode.isBlank()) {
            payload.put("verify_code", verifyCode);
        }
        if (licenseNumber != null && !licenseNumber.isBlank()) {
            payload.put("license_number", licenseNumber);
        }
        if (customFields != null) {
            payload.putAll(customFields);
        }

        return request(payload);
    }

    private Object toNumberIfPossible(String templateId) {
        try {
            return Long.parseLong(templateId.trim());
        } catch (NumberFormatException | NullPointerException e) {
            return templateId;
        }
    }

    private Map<String, Object> request(Map<String, Object> payload) {
        String body;
        try {
            body = objectMapper.writeValueAsString(payload);
        } catch (IOException e) {
            throw new CertifyMeApiException("Failed to serialize CertifyMe request payload", e);
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(timeout)
                .header("Authorization", apiToken)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        int attempt = 0;
        while (true) {
            attempt++;
            log.info("CertifyMe API request starting (attempt {}): POST {}", attempt, endpoint);
            HttpResponse<String> response;
            try {
                response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            } catch (IOException | InterruptedException e) {
                if (attempt > maxRetries) {
                    throw new CertifyMeConnectionException("Could not reach CertifyMe API: " + e.getMessage(), e);
                }
                backoff(attempt);
                continue;
            }

            log.info("CertifyMe API request finished: POST {} -> HTTP {}", endpoint, response.statusCode());
            Map<String, Object> responseBody = safeParse(response.body());

            int status = response.statusCode();
            if (status == 429 || status >= 500) {
                if (attempt > maxRetries) {
                    if (status == 429) {
                        throw new CertifyMeRateLimitException("CertifyMe API rate limit exceeded.", status, response.body());
                    }
                    throw new CertifyMeServerException("CertifyMe API returned a server error.", status, response.body());
                }
                backoff(attempt);
                continue;
            }
            if (status == 401 || status == 403) {
                throw new CertifyMeAuthenticationException("CertifyMe API rejected the configured API token.", status, response.body());
            }
            if (status == 404) {
                throw new CertifyMeNotFoundException(
                        "CertifyMe returned 404 - check the configured template ID exists on this server.", status, response.body());
            }
            if (status == 400 || status == 422) {
                throw new CertifyMeValidationException("CertifyMe API rejected the request payload.", status, response.body());
            }
            if (status >= 400) {
                throw new CertifyMeApiException("CertifyMe API returned unexpected status " + status, status, response.body());
            }

            return responseBody;
        }
    }

    private Map<String, Object> safeParse(String body) {
        try {
            return objectMapper.readValue(body, Map.class);
        } catch (IOException e) {
            Map<String, Object> raw = new HashMap<>();
            raw.put("raw", body);
            return raw;
        }
    }

    private void backoff(int attempt) {
        try {
            Thread.sleep(1000L * (1L << Math.min(attempt, 5)));
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }
}
