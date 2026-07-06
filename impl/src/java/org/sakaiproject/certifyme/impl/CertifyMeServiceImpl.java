package org.sakaiproject.certifyme.impl;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.extern.slf4j.Slf4j;
import lombok.Setter;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import org.sakaiproject.certifyme.api.CertifyMeApiException;
import org.sakaiproject.certifyme.api.CertifyMeCertificateInfo;
import org.sakaiproject.certifyme.api.CertifyMeCertificateStatus;
import org.sakaiproject.certifyme.api.CertifyMeConfig;
import org.sakaiproject.certifyme.api.CertifyMeConnectionException;
import org.sakaiproject.certifyme.api.CertifyMeServerException;
import org.sakaiproject.certifyme.api.CertifyMeService;
import org.sakaiproject.certifyme.model.CertifyMeCertificateRecord;
import org.sakaiproject.certifyme.model.CertifyMeConfigRecord;
import org.sakaiproject.grading.api.CourseGradeTransferBean;
import org.sakaiproject.grading.api.GradingService;
import org.sakaiproject.site.api.Site;
import org.sakaiproject.site.api.SiteService;
import org.sakaiproject.user.api.User;
import org.sakaiproject.user.api.UserDirectoryService;

/**
 * Orchestrates configuration, the pull-based "has this student passed"
 * check, and CertifyMe issuance - the Sakai analogue of
 * {@code signals.py}/{@code tasks.py}/{@code models.py} combined, adapted to
 * Sakai's architecture (no ready-made "course passed" event, no Celery).
 *
 * Issuance calls run on a background {@link ExecutorService} rather than the
 * calling (grading UI / observer) thread - the same "never block the
 * request" principle as the Open edX plugin's Celery task, implemented with
 * Sakai's own concurrency primitives instead.
 */
@Slf4j
public class CertifyMeServiceImpl implements CertifyMeService {

    @Setter
    private CertifyMeDao dao;
    @Setter
    private GradingService gradingService;
    @Setter
    private SiteService siteService;
    @Setter
    private UserDirectoryService userDirectoryService;
    @Setter
    private PlatformTransactionManager transactionManager;

    private final ObjectMapper objectMapper = new ObjectMapper();
    // A dedicated small pool, not the request-handling thread pool - mirrors
    // "Prefer Kernel scheduling/executor services over creating new thread
    // pools" from AGENTS.md loosely; a fixed pool here is deliberately small
    // and scoped to this tool only, not a general-purpose pool.
    private final ExecutorService issuanceExecutor = Executors.newFixedThreadPool(2);

    @Override
    public CertifyMeConfig getConfiguration() {
        CertifyMeConfigRecord record = dao.getConfiguration();
        if (record == null) {
            return new CertifyMeConfig();
        }
        return toDto(record);
    }

    @Override
    public void saveConfiguration(CertifyMeConfig config, String savedByUserId) {
        CertifyMeConfigRecord record = dao.getConfiguration();
        if (record == null) {
            record = new CertifyMeConfigRecord();
        }
        record.setEnabled(config.isEnabled());
        record.setServer(config.getServer());
        record.setApiToken(config.getApiToken());
        record.setTemplateId(config.getTemplateId());
        record.setText(config.getText());
        record.setVerifyMode(config.getVerifyMode());
        record.setVerifyCode(config.getVerifyCode());
        record.setLicenseNumber(config.getLicenseNumber());
        record.setCustomFields(config.getCustomFields());
        record.setAutoIssueCertificates(config.isAutoIssueCertificates());
        record.setApiTimeoutSeconds(config.getApiTimeoutSeconds());
        record.setApiMaxRetries(config.getApiMaxRetries());
        record.setPassingScore(config.getPassingScore());
        record.setModified(new Date());
        record.setModifiedByUserId(savedByUserId);
        dao.saveConfiguration(record);
        log.info("CertifyMe configuration saved by user {}", savedByUserId);
    }

    @Override
    public void checkAndIssueIfPassing(String userId, String siteId) {
        CertifyMeConfig config = getConfiguration();
        if (!config.isEnabled() || !config.isAutoIssueCertificates()) {
            return;
        }

        CertifyMeCertificateRecord existing = dao.getByUserAndSite(userId, siteId);
        if (existing != null && CertifyMeCertificateStatus.ISSUED.name().equals(existing.getStatus())) {
            return;
        }

        Double percentage = getCurrentPercentage(userId, siteId);
        if (percentage == null || percentage < config.getPassingScore()) {
            return;
        }

        log.info("User {} crossed passing threshold ({} >= {}) in site {}; queuing CertifyMe issuance",
                userId, percentage, config.getPassingScore(), siteId);
        issueCertificateForUser(userId, siteId);
    }

    /**
     * Computes the student's current course grade as a 0-100 percentage.
     * Sakai has no single "final grade" event to trust (see class javadoc),
     * so this recomputes it directly from the Gradebook on every call - the
     * same approach as sakaicontrib/certification's FinalGradeScoreCriterion.
     * Returns null if no grade is available yet (nothing to compare).
     */
    private Double getCurrentPercentage(String userId, String siteId) {
        CourseGradeTransferBean grade = gradingService.getCourseGradeForStudent(siteId, userId);
        if (grade == null) {
            return null;
        }
        if (grade.getPointsEarned() != null && grade.getTotalPointsPossible() != null
                && grade.getTotalPointsPossible() > 0) {
            return (grade.getPointsEarned() / grade.getTotalPointsPossible()) * 100.0;
        }
        String calculated = grade.getCalculatedGrade();
        if (calculated != null) {
            try {
                return Double.parseDouble(calculated.replace("%", "").trim());
            } catch (NumberFormatException e) {
                log.debug("Could not parse calculated grade '{}' as a percentage for user {} site {}",
                        calculated, userId, siteId);
            }
        }
        return null;
    }

    @Override
    public void issueCertificateForUser(String userId, String siteId) {
        CertifyMeCertificateRecord record = dao.getByUserAndSite(userId, siteId);
        if (record == null) {
            // Live-tested finding: do NOT pre-assign the id here. The hbm.xml
            // "uuid.hex" generator is meant to assign it during INSERT when
            // null; a manually-assigned non-null id on a transient object
            // makes Hibernate's saveOrUpdate() attempt an UPDATE instead,
            // which affects 0 rows and throws StaleStateException.
            record = new CertifyMeCertificateRecord();
            record.setUserId(userId);
            record.setSiteId(siteId);
            record.setStatus(CertifyMeCertificateStatus.PENDING.name());
            record.setRetryCount(0);
            record.setCreated(new Date());
        }
        if (CertifyMeCertificateStatus.ISSUED.name().equals(record.getStatus())) {
            log.info("Certificate already issued for user {} site {}; skipping", userId, siteId);
            return;
        }
        record.setModified(new Date());
        dao.save(record);

        final String recordId = record.getId();
        issuanceExecutor.submit(() -> performIssuance(recordId));
    }

    /**
     * Live-tested finding: this runs on a background thread submitted from
     * inside the caller's @Transactional method (issueCertificateForUser/
     * retryCertificate). Spring only commits that transaction *after* the
     * method body returns, but the executor can start this task immediately
     * - so the very first lookup can race the commit and see nothing yet
     * under READ_COMMITTED. A short bounded retry absorbs that window
     * without needing a heavier afterCommit-synchronization mechanism.
     */
    private CertifyMeCertificateRecord getByIdWithCommitRetry(String recordId) {
        CertifyMeCertificateRecord record = dao.getById(recordId);
        for (int attempt = 0; record == null && attempt < 10; attempt++) {
            try {
                Thread.sleep(300);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            }
            record = dao.getById(recordId);
        }
        return record;
    }

    /**
     * Submitted to a plain ExecutorService via submit(Runnable) - any
     * exception escaping this method is captured in the discarded Future and
     * never surfaces anywhere (a real, live-tested failure mode: a Hibernate
     * exception here was completely silent in both application logs until
     * this outer catch-all was added). Never let an exception leave this
     * method uncaught.
     */
    private void performIssuance(String recordId) {
        try {
            performIssuanceInternal(recordId);
        } catch (Throwable t) {
            log.error("Unexpected error in performIssuance for record {}: {}", recordId, t.getMessage(), t);
        }
    }

    private void performIssuanceInternal(String recordId) {
        CertifyMeCertificateRecord record = getByIdWithCommitRetry(recordId);
        if (record == null) {
            log.warn("CertifyMe certificate record {} disappeared before issuance could run", recordId);
            return;
        }

        CertifyMeConfig config = getConfiguration();
        User user;
        Site site;
        try {
            user = userDirectoryService.getUser(record.getUserId());
            site = siteService.getSite(record.getSiteId());
        } catch (Exception e) {
            markFailed(record, "Could not resolve user/site: " + e.getMessage());
            return;
        }

        Map<String, String> customFields = parseCustomFields(config.getCustomFields(), site.getTitle(),
                user.getDisplayName(), user.getEmail());

        try {
            CertifyMeApiClient client = new CertifyMeApiClient(
                    config.getServer(), config.getApiToken(), config.getApiTimeoutSeconds(), config.getApiMaxRetries());

            Map<String, Object> response = client.issueCredential(
                    user.getDisplayName(), user.getEmail(), config.getTemplateId(), config.getText(),
                    config.getVerifyMode(), config.getVerifyCode(), config.getLicenseNumber(), customFields);

            record.setStatus(CertifyMeCertificateStatus.ISSUED.name());
            record.setCertificateId(stringValue(response.get("credential_UID")));
            String verificationUrl = stringValue(response.get("credential_url"));
            if (verificationUrl == null) {
                verificationUrl = stringValue(response.get("credential_customURL"));
            }
            record.setVerificationUrl(verificationUrl);
            record.setIssuedAt(new Date());
            record.setResponseJson(toJson(response));
            record.setFailureReason(null);
            record.setModified(new Date());
            saveInTransaction(record);
            log.info("Issued CertifyMe certificate {} for user {} site {}",
                    record.getCertificateId(), record.getUserId(), record.getSiteId());
        } catch (CertifyMeConnectionException | CertifyMeServerException e) {
            record.setRetryCount(record.getRetryCount() + 1);
            if (record.getRetryCount() >= config.getApiMaxRetries()) {
                markFailed(record, e.getMessage());
            } else {
                record.setStatus(CertifyMeCertificateStatus.PENDING.name());
                record.setFailureReason(e.getMessage());
                record.setModified(new Date());
                saveInTransaction(record);
                log.warn("Retryable CertifyMe error issuing certificate (attempt {}) user {} site {}: {}",
                        record.getRetryCount(), record.getUserId(), record.getSiteId(), e.getMessage());
            }
        } catch (CertifyMeApiException e) {
            markFailed(record, e.getMessage());
        }
    }

    /**
     * Live-tested finding: performIssuance runs on a plain background thread,
     * outside any Spring-managed transaction (private/self method calls
     * bypass the CertifyMeService proxy's transactional advice entirely).
     * Without an active transaction, Hibernate opened the session in
     * FlushMode.MANUAL / read-only, and dao.save() failed with "Write
     * operations are not allowed in read-only mode" - silently, since the
     * exception was inside a submit(Runnable) Future nobody inspected, until
     * the outer catch-all in performIssuance() surfaced it. Wrapping the save
     * in an explicit TransactionTemplate gives it a real, writable
     * transaction regardless of which thread calls it.
     */
    private void saveInTransaction(CertifyMeCertificateRecord record) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> dao.save(record));
    }

    private void markFailed(CertifyMeCertificateRecord record, String reason) {
        record.setStatus(CertifyMeCertificateStatus.FAILED.name());
        record.setFailureReason(reason);
        record.setModified(new Date());
        saveInTransaction(record);
        log.error("Permanent CertifyMe error issuing certificate user {} site {}: {}",
                record.getUserId(), record.getSiteId(), reason);
    }

    /**
     * Parses "FieldName=value" lines into Custom.FieldName payload entries,
     * substituting {course_name}/{student_name}/{student_email}/{date}
     * tokens - identical mechanism to Open edX's tasks.py
     * _parse_custom_fields(), since it's the same CertifyMe payload contract.
     */
    private Map<String, String> parseCustomFields(String raw, String courseName, String studentName, String studentEmail) {
        Map<String, String> fields = new HashMap<>();
        if (raw == null || raw.isBlank()) {
            return fields;
        }
        String dateStr = new java.text.SimpleDateFormat("dd MMM yyyy").format(new Date());
        for (String line : raw.split("\n")) {
            line = line.trim();
            if (line.isEmpty() || !line.contains("=")) {
                continue;
            }
            int idx = line.indexOf('=');
            String name = line.substring(0, idx).trim();
            String value = line.substring(idx + 1).trim();
            if (name.isEmpty()) {
                continue;
            }
            if (name.startsWith("Custom.")) {
                name = name.substring("Custom.".length());
            }
            value = value.replace("{course_name}", courseName == null ? "" : courseName)
                    .replace("{student_name}", studentName == null ? "" : studentName)
                    .replace("{student_email}", studentEmail == null ? "" : studentEmail)
                    .replace("{date}", dateStr);
            fields.put("Custom." + name, value);
        }
        return fields;
    }

    @Override
    public void bulkIssueForSite(String siteId) {
        try {
            Site site = siteService.getSite(siteId);
            for (Object memberObj : site.getMembers()) {
                org.sakaiproject.authz.api.Member member = (org.sakaiproject.authz.api.Member) memberObj;
                if (!member.isActive()) {
                    continue;
                }
                String userId = member.getUserId();
                CertifyMeCertificateRecord existing = dao.getByUserAndSite(userId, siteId);
                if (existing != null && CertifyMeCertificateStatus.ISSUED.name().equals(existing.getStatus())) {
                    continue;
                }
                checkAndIssueIfPassing(userId, siteId);
            }
        } catch (Exception e) {
            log.error("Bulk issuance failed for site {}: {}", siteId, e.getMessage(), e);
        }
    }

    @Override
    public void retryCertificate(String certificateRecordId) {
        CertifyMeCertificateRecord record = dao.getById(certificateRecordId);
        if (record == null) {
            log.warn("Cannot retry unknown CertifyMe certificate record {}", certificateRecordId);
            return;
        }
        record.setStatus(CertifyMeCertificateStatus.PENDING.name());
        record.setModified(new Date());
        dao.save(record);
        issuanceExecutor.submit(() -> performIssuance(certificateRecordId));
    }

    @Override
    public List<CertifyMeCertificateInfo> getCertificatesForUser(String userId) {
        List<CertifyMeCertificateInfo> results = new ArrayList<>();
        for (CertifyMeCertificateRecord record : dao.getByUser(userId)) {
            results.add(toDto(record));
        }
        return results;
    }

    @Override
    public List<CertifyMeCertificateInfo> getCertificatesForSite(String siteId) {
        List<CertifyMeCertificateInfo> results = new ArrayList<>();
        for (CertifyMeCertificateRecord record : dao.getBySite(siteId)) {
            results.add(toDto(record));
        }
        return results;
    }

    @Override
    public CertifyMeCertificateInfo getCertificateById(String certificateRecordId) {
        CertifyMeCertificateRecord record = dao.getById(certificateRecordId);
        return record == null ? null : toDto(record);
    }

    private CertifyMeConfig toDto(CertifyMeConfigRecord record) {
        CertifyMeConfig config = new CertifyMeConfig();
        config.setEnabled(record.isEnabled());
        config.setServer(record.getServer());
        config.setApiToken(record.getApiToken());
        config.setTemplateId(record.getTemplateId());
        config.setText(record.getText());
        config.setVerifyMode(record.getVerifyMode());
        config.setVerifyCode(record.getVerifyCode());
        config.setLicenseNumber(record.getLicenseNumber());
        config.setCustomFields(record.getCustomFields());
        config.setAutoIssueCertificates(record.isAutoIssueCertificates());
        config.setApiTimeoutSeconds(record.getApiTimeoutSeconds());
        config.setApiMaxRetries(record.getApiMaxRetries());
        config.setPassingScore(record.getPassingScore());
        return config;
    }

    private CertifyMeCertificateInfo toDto(CertifyMeCertificateRecord record) {
        CertifyMeCertificateInfo info = new CertifyMeCertificateInfo();
        info.setId(record.getId());
        info.setUserId(record.getUserId());
        info.setSiteId(record.getSiteId());
        info.setStatus(CertifyMeCertificateStatus.valueOf(record.getStatus()));
        info.setCertificateId(record.getCertificateId());
        info.setVerificationUrl(record.getVerificationUrl());
        info.setIssuedAt(record.getIssuedAt());
        info.setRetryCount(record.getRetryCount());
        info.setFailureReason(record.getFailureReason());
        info.setCreated(record.getCreated());
        info.setModified(record.getModified());
        return info;
    }

    private String stringValue(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private String toJson(Map<String, Object> map) {
        try {
            return objectMapper.writeValueAsString(map);
        } catch (IOException e) {
            return "{}";
        }
    }
}
