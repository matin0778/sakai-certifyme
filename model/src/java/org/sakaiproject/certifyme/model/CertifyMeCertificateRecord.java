package org.sakaiproject.certifyme.model;

import java.util.Date;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Persistent form of {@link org.sakaiproject.certifyme.api.CertifyMeCertificateInfo}.
 * Mirrors {@code CertifyMeCertificate} in the Open edX plugin: local system
 * of record for "was a credential successfully requested for this
 * (user, site) pair," including CertifyMe's real returned
 * {@code certificate_id}/{@code verification_url} once proven issued.
 */
@Data
@EqualsAndHashCode(of = "id")
public class CertifyMeCertificateRecord {

    private String id;
    private String userId;
    private String siteId;
    /** Stored as the enum name (PENDING/ISSUED/FAILED) - see {@link org.sakaiproject.certifyme.api.CertifyMeCertificateStatus}. */
    private String status;
    private String certificateId;
    private String verificationUrl;
    private Date issuedAt;
    /** Raw JSON response from CertifyMe, kept for audit/debugging - mirrors response_json in the Open edX plugin. */
    private String responseJson;
    private int retryCount;
    private String failureReason;
    private Date created;
    private Date modified;
}
