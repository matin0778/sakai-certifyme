package org.sakaiproject.certifyme.api;

/**
 * Admin-editable CertifyMe configuration, mirroring
 * {@code CertifyMeConfiguration} in the Open edX plugin. A plain DTO here in
 * the api module; the impl module is responsible for persisting it (in the
 * model module's Hibernate entity) so tool code never has to depend on the
 * persistence layer directly.
 */
public class CertifyMeConfig {

    private boolean enabled;
    private String server = CertifyMeServer.APAC.getKey();
    private String apiToken;
    private String templateId;
    private String text;
    private String verifyMode = "None";
    private String verifyCode;
    private String licenseNumber;
    private String customFields;
    private boolean autoIssueCertificates;
    private int apiTimeoutSeconds = 30;
    private int apiMaxRetries = 3;
    private double passingScore = 60.0;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getServer() {
        return server;
    }

    public void setServer(String server) {
        this.server = server;
    }

    public String getApiToken() {
        return apiToken;
    }

    public void setApiToken(String apiToken) {
        this.apiToken = apiToken;
    }

    public String getTemplateId() {
        return templateId;
    }

    public void setTemplateId(String templateId) {
        this.templateId = templateId;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public String getVerifyMode() {
        return verifyMode;
    }

    public void setVerifyMode(String verifyMode) {
        this.verifyMode = verifyMode;
    }

    public String getVerifyCode() {
        return verifyCode;
    }

    public void setVerifyCode(String verifyCode) {
        this.verifyCode = verifyCode;
    }

    public String getLicenseNumber() {
        return licenseNumber;
    }

    public void setLicenseNumber(String licenseNumber) {
        this.licenseNumber = licenseNumber;
    }

    /**
     * One "FieldName=value" pair per line, sent as "Custom.FieldName" in the
     * API payload. Supports {course_name}, {student_name}, {student_email},
     * {date} tokens - the only way course/completion data reaches the
     * credential, since CertifyMe's API has no dedicated course field.
     */
    public String getCustomFields() {
        return customFields;
    }

    public void setCustomFields(String customFields) {
        this.customFields = customFields;
    }

    public boolean isAutoIssueCertificates() {
        return autoIssueCertificates;
    }

    public void setAutoIssueCertificates(boolean autoIssueCertificates) {
        this.autoIssueCertificates = autoIssueCertificates;
    }

    public int getApiTimeoutSeconds() {
        return apiTimeoutSeconds;
    }

    public void setApiTimeoutSeconds(int apiTimeoutSeconds) {
        this.apiTimeoutSeconds = apiTimeoutSeconds;
    }

    public int getApiMaxRetries() {
        return apiMaxRetries;
    }

    public void setApiMaxRetries(int apiMaxRetries) {
        this.apiMaxRetries = apiMaxRetries;
    }

    /**
     * Passing threshold (percentage, 0-100) used to decide whether a
     * student's current course grade counts as "passed" for automatic
     * issuance. Sakai has no built-in "passing grade" event (unlike Moodle's
     * course_completed or Open edX's COURSE_PASSING_STATUS_UPDATED), so this
     * is computed locally against the Gradebook - the same approach used by
     * the existing sakaicontrib/certification tool's FinalGradeScoreCriterion.
     */
    public double getPassingScore() {
        return passingScore;
    }

    public void setPassingScore(double passingScore) {
        this.passingScore = passingScore;
    }
}
