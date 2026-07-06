package org.sakaiproject.certifyme.api;

/** CertifyMe returned 429. Retryable. */
public class CertifyMeRateLimitException extends CertifyMeServerException {
    public CertifyMeRateLimitException(String message, Integer statusCode, String responseBody) {
        super(message, statusCode, responseBody);
    }
}
