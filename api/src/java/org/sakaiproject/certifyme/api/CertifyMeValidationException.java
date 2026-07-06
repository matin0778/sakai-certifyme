package org.sakaiproject.certifyme.api;

/** CertifyMe rejected the request payload (400/422). Not retryable. */
public class CertifyMeValidationException extends CertifyMeApiException {
    public CertifyMeValidationException(String message, Integer statusCode, String responseBody) {
        super(message, statusCode, responseBody);
    }
}
