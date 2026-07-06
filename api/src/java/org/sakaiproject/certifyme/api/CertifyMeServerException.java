package org.sakaiproject.certifyme.api;

/** CertifyMe returned a 5xx. Retryable. */
public class CertifyMeServerException extends CertifyMeApiException {
    public CertifyMeServerException(String message, Integer statusCode, String responseBody) {
        super(message, statusCode, responseBody);
    }
}
