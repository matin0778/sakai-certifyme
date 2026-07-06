package org.sakaiproject.certifyme.api;

/**
 * CertifyMe returned 404 - e.g. the configured template ID doesn't exist on
 * this server. Not retryable.
 */
public class CertifyMeNotFoundException extends CertifyMeApiException {
    public CertifyMeNotFoundException(String message, Integer statusCode, String responseBody) {
        super(message, statusCode, responseBody);
    }
}
