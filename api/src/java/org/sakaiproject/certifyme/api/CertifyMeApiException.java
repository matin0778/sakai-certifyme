package org.sakaiproject.certifyme.api;

/**
 * Base exception for all CertifyMe API failures.
 *
 * Mirrors the exception hierarchy already proven in the Open edX plugin's
 * {@code api.py}: the CertifyMe HTTP contract, status-code mapping, and
 * retryable/non-retryable distinction are identical here, since it's the
 * same external API.
 */
public class CertifyMeApiException extends RuntimeException {

    private final Integer statusCode;
    private final String responseBody;

    public CertifyMeApiException(String message) {
        this(message, null, null);
    }

    public CertifyMeApiException(String message, Integer statusCode, String responseBody) {
        super(message);
        this.statusCode = statusCode;
        this.responseBody = responseBody;
    }

    public CertifyMeApiException(String message, Throwable cause) {
        super(message, cause);
        this.statusCode = null;
        this.responseBody = null;
    }

    public Integer getStatusCode() {
        return statusCode;
    }

    public String getResponseBody() {
        return responseBody;
    }
}
