package org.sakaiproject.certifyme.api;

/** Network-level failure (DNS, timeout, refused connection, etc). Retryable. */
public class CertifyMeConnectionException extends CertifyMeApiException {
    public CertifyMeConnectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
