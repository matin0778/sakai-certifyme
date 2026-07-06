package org.sakaiproject.certifyme.api;

import java.util.List;

/**
 * Main entry point for the CertifyMe Sakai tool. Mirrors the responsibilities
 * split across {@code api.py}/{@code tasks.py}/{@code models.py} in the Open
 * edX plugin: HTTP calls to CertifyMe, local issuance bookkeeping, and the
 * decision of whether a student currently qualifies for a certificate.
 *
 * Unlike Moodle's {@code course_completed} event or Open edX's
 * {@code COURSE_PASSING_STATUS_UPDATED}, Sakai has no built-in "student
 * passed" signal. {@link #checkAndIssueIfPassing} is called from a grade
 * -change observer (see the impl module) and computes the student's current
 * course grade itself via Sakai's GradingService, following the same
 * approach as the existing {@code sakaicontrib/certification} tool's
 * FinalGradeScoreCriterion - not a proven, ready-made hook the way Moodle
 * and Open edX provided.
 */
public interface CertifyMeService {

    /** Returns the current configuration, or a disabled default if none has been saved yet. */
    CertifyMeConfig getConfiguration();

    /** Saves the configuration. Every save should be audited (who/when), mirroring ConfigurationModel's history. */
    void saveConfiguration(CertifyMeConfig config, String savedByUserId);

    /**
     * Called from the grade-change observer for every graded event. Recomputes
     * the student's current course grade in {@code siteId} and, if it now
     * meets {@link CertifyMeConfig#getPassingScore()} and no certificate has
     * been issued yet for this (user, site) pair, queues issuance. A no-op if
     * the student was already issued a certificate or hasn't reached the
     * threshold. Never throws for expected "not passing yet" cases - only for
     * genuine configuration/lookup failures.
     */
    void checkAndIssueIfPassing(String userId, String siteId);

    /** Manually issues a certificate for one user/site pair, regardless of their current grade. Used by instructor tools. */
    void issueCertificateForUser(String userId, String siteId);

    /** Queues issuance for every active member of {@code siteId} who doesn't already have one and currently meets the passing threshold. */
    void bulkIssueForSite(String siteId);

    /** Re-attempts issuance for a certificate record currently in FAILED status. */
    void retryCertificate(String certificateRecordId);

    /** All issuance records for one learner, across every site - backs a "My Certificates" page. */
    List<CertifyMeCertificateInfo> getCertificatesForUser(String userId);

    /** All issuance records for one site - backs the instructor tools page. */
    List<CertifyMeCertificateInfo> getCertificatesForSite(String siteId);

    /** A single issuance record by its local id - backs the public verify page. */
    CertifyMeCertificateInfo getCertificateById(String certificateRecordId);
}
