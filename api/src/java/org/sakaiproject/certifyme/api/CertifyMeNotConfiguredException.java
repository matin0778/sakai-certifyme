package org.sakaiproject.certifyme.api;

/** No usable CertifyMe configuration (missing API token) exists yet. Not retryable. */
public class CertifyMeNotConfiguredException extends CertifyMeApiException {
    public CertifyMeNotConfiguredException(String message) {
        super(message);
    }
}
