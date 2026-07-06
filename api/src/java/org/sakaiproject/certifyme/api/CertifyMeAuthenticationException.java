package org.sakaiproject.certifyme.api;

/** CertifyMe rejected the configured API token (401/403). Not retryable. */
public class CertifyMeAuthenticationException extends CertifyMeApiException {
    public CertifyMeAuthenticationException(String message, Integer statusCode, String responseBody) {
        super(message, statusCode, responseBody);
    }
}
