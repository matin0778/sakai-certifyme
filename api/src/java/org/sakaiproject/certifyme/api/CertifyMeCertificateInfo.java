package org.sakaiproject.certifyme.api;

import java.util.Date;

/**
 * Read-only view of a single issuance record, mirroring
 * {@code CertifyMeCertificate} in the Open edX plugin. Returned by
 * {@link CertifyMeService} to callers (tool pages) that should not depend on
 * the Hibernate persistence entity directly.
 */
public class CertifyMeCertificateInfo {

    private String id;
    private String userId;
    private String siteId;
    private CertifyMeCertificateStatus status;
    private String certificateId;
    private String verificationUrl;
    private Date issuedAt;
    private int retryCount;
    private String failureReason;
    private Date created;
    private Date modified;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getSiteId() {
        return siteId;
    }

    public void setSiteId(String siteId) {
        this.siteId = siteId;
    }

    public CertifyMeCertificateStatus getStatus() {
        return status;
    }

    public void setStatus(CertifyMeCertificateStatus status) {
        this.status = status;
    }

    public String getCertificateId() {
        return certificateId;
    }

    public void setCertificateId(String certificateId) {
        this.certificateId = certificateId;
    }

    public String getVerificationUrl() {
        return verificationUrl;
    }

    public void setVerificationUrl(String verificationUrl) {
        this.verificationUrl = verificationUrl;
    }

    public Date getIssuedAt() {
        return issuedAt;
    }

    public void setIssuedAt(Date issuedAt) {
        this.issuedAt = issuedAt;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public void setRetryCount(int retryCount) {
        this.retryCount = retryCount;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public Date getCreated() {
        return created;
    }

    public void setCreated(Date created) {
        this.created = created;
    }

    public Date getModified() {
        return modified;
    }

    public void setModified(Date modified) {
        this.modified = modified;
    }
}
