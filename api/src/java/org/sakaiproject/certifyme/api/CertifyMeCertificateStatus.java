package org.sakaiproject.certifyme.api;

/** Local issuance status, mirroring {@code CertifyMeCertificate.Status} in the Open edX plugin. */
public enum CertifyMeCertificateStatus {
    PENDING,
    ISSUED,
    FAILED
}
