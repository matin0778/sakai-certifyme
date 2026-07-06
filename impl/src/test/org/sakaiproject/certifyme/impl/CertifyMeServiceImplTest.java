package org.sakaiproject.certifyme.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import org.sakaiproject.certifyme.api.CertifyMeCertificateStatus;
import org.sakaiproject.certifyme.model.CertifyMeCertificateRecord;
import org.sakaiproject.certifyme.model.CertifyMeConfigRecord;
import org.sakaiproject.grading.api.CourseGradeTransferBean;
import org.sakaiproject.grading.api.GradingService;

/**
 * Unit tests for the pure decision logic in CertifyMeServiceImpl: whether a
 * student has crossed the passing threshold, and the custom-fields token
 * substitution used when building a CertifyMe credential request. Both are
 * exercised with mocked collaborators (dao/gradingService) so they run
 * without a live Sakai instance - unlike checkAndIssueIfPassing's downstream
 * issuance, which needs a real deployment (see README's "Live-tested, not
 * just built" section for that proof).
 */
public class CertifyMeServiceImplTest {

    private CertifyMeDao dao;
    private GradingService gradingService;
    private CertifyMeServiceImpl service;

    @Before
    public void setUp() {
        dao = mock(CertifyMeDao.class);
        gradingService = mock(GradingService.class);
        service = spy(new CertifyMeServiceImpl());
        service.setDao(dao);
        service.setGradingService(gradingService);
    }

    private CertifyMeConfigRecord enabledConfig(double passingScore) {
        CertifyMeConfigRecord config = new CertifyMeConfigRecord();
        config.setEnabled(true);
        config.setAutoIssueCertificates(true);
        config.setPassingScore(passingScore);
        return config;
    }

    @Test
    public void checkAndIssueIfPassing_disabled_doesNotIssue() {
        CertifyMeConfigRecord config = enabledConfig(60.0);
        config.setEnabled(false);
        when(dao.getConfiguration()).thenReturn(config);
        doNothing().when(service).issueCertificateForUser(anyString(), anyString());

        service.checkAndIssueIfPassing("jdoe", "site-1");

        verify(service, never()).issueCertificateForUser(any(), any());
    }

    @Test
    public void checkAndIssueIfPassing_autoIssueDisabled_doesNotIssue() {
        CertifyMeConfigRecord config = enabledConfig(60.0);
        config.setAutoIssueCertificates(false);
        when(dao.getConfiguration()).thenReturn(config);
        doNothing().when(service).issueCertificateForUser(anyString(), anyString());

        service.checkAndIssueIfPassing("jdoe", "site-1");

        verify(service, never()).issueCertificateForUser(any(), any());
    }

    @Test
    public void checkAndIssueIfPassing_alreadyIssued_doesNotReissue() {
        when(dao.getConfiguration()).thenReturn(enabledConfig(60.0));
        CertifyMeCertificateRecord existing = new CertifyMeCertificateRecord();
        existing.setStatus(CertifyMeCertificateStatus.ISSUED.name());
        when(dao.getByUserAndSite("jdoe", "site-1")).thenReturn(existing);
        doNothing().when(service).issueCertificateForUser(anyString(), anyString());

        service.checkAndIssueIfPassing("jdoe", "site-1");

        verify(service, never()).issueCertificateForUser(any(), any());
    }

    @Test
    public void checkAndIssueIfPassing_belowThreshold_doesNotIssue() {
        when(dao.getConfiguration()).thenReturn(enabledConfig(60.0));
        when(dao.getByUserAndSite("jdoe", "site-1")).thenReturn(null);
        when(gradingService.getCourseGradeForStudent("site-1", "jdoe"))
                .thenReturn(gradeOf(40.0, 100.0));
        doNothing().when(service).issueCertificateForUser(anyString(), anyString());

        service.checkAndIssueIfPassing("jdoe", "site-1");

        verify(service, never()).issueCertificateForUser(any(), any());
    }

    @Test
    public void checkAndIssueIfPassing_noGradeYet_doesNotIssue() {
        when(dao.getConfiguration()).thenReturn(enabledConfig(60.0));
        when(dao.getByUserAndSite("jdoe", "site-1")).thenReturn(null);
        when(gradingService.getCourseGradeForStudent("site-1", "jdoe")).thenReturn(null);
        doNothing().when(service).issueCertificateForUser(anyString(), anyString());

        service.checkAndIssueIfPassing("jdoe", "site-1");

        verify(service, never()).issueCertificateForUser(any(), any());
    }

    @Test
    public void checkAndIssueIfPassing_meetsThreshold_issues() {
        when(dao.getConfiguration()).thenReturn(enabledConfig(60.0));
        when(dao.getByUserAndSite("jdoe", "site-1")).thenReturn(null);
        when(gradingService.getCourseGradeForStudent("site-1", "jdoe"))
                .thenReturn(gradeOf(95.0, 100.0));
        doNothing().when(service).issueCertificateForUser(anyString(), anyString());

        service.checkAndIssueIfPassing("jdoe", "site-1");

        verify(service, times(1)).issueCertificateForUser(eq("jdoe"), eq("site-1"));
    }

    @Test
    public void getCurrentPercentage_prefersPointsOverCalculatedGrade() {
        when(gradingService.getCourseGradeForStudent("site-1", "jdoe"))
                .thenReturn(gradeOf(45.0, 50.0));

        Double percentage = service.getCurrentPercentage("jdoe", "site-1");

        assertEquals(90.0, percentage, 0.0001);
    }

    @Test
    public void getCurrentPercentage_fallsBackToCalculatedGradeString() {
        CourseGradeTransferBean grade = new CourseGradeTransferBean();
        grade.setCalculatedGrade("77.5%");
        when(gradingService.getCourseGradeForStudent("site-1", "jdoe")).thenReturn(grade);

        Double percentage = service.getCurrentPercentage("jdoe", "site-1");

        assertEquals(77.5, percentage, 0.0001);
    }

    @Test
    public void getCurrentPercentage_unparseableCalculatedGrade_returnsNull() {
        CourseGradeTransferBean grade = new CourseGradeTransferBean();
        grade.setCalculatedGrade("Incomplete");
        when(gradingService.getCourseGradeForStudent("site-1", "jdoe")).thenReturn(grade);

        assertNull(service.getCurrentPercentage("jdoe", "site-1"));
    }

    @Test
    public void parseCustomFields_substitutesAllTokens() {
        String raw = "Course=  {course_name}  \nCustom.Extra=hi {student_name}\nBadLineNoEquals\n=NoName";

        Map<String, String> fields = service.parseCustomFields(raw, "Intro to Testing", "Jane Doe", "jane@example.com");

        assertEquals("Intro to Testing", fields.get("Custom.Course"));
        assertEquals("hi Jane Doe", fields.get("Custom.Extra"));
        assertEquals(2, fields.size());
    }

    @Test
    public void parseCustomFields_blankInput_returnsEmptyMap() {
        assertTrue(service.parseCustomFields(null, "c", "s", "e").isEmpty());
        assertTrue(service.parseCustomFields("   ", "c", "s", "e").isEmpty());
    }

    private CourseGradeTransferBean gradeOf(double pointsEarned, double totalPoints) {
        CourseGradeTransferBean grade = new CourseGradeTransferBean();
        grade.setPointsEarned(pointsEarned);
        grade.setTotalPointsPossible(totalPoints);
        return grade;
    }
}
