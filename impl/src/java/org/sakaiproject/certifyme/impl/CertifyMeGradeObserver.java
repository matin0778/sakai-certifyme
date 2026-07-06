package org.sakaiproject.certifyme.impl;

import java.util.Observable;
import java.util.Observer;

import lombok.extern.slf4j.Slf4j;
import lombok.Setter;

import org.sakaiproject.certifyme.api.CertifyMeService;
import org.sakaiproject.event.api.Event;
import org.sakaiproject.event.api.EventTrackingService;

/**
 * Registers with Sakai's {@link EventTrackingService} for gradebook events
 * and, on every grade change, asks {@link CertifyMeService} to check whether
 * the affected student now qualifies for a certificate.
 *
 * This is the Sakai equivalent of the Open edX plugin's {@code signals.py}
 * subscribing to {@code COURSE_PASSING_STATUS_UPDATED} - except Sakai has no
 * such ready-made "student passed" event, only raw grade-change events
 * ({@code gradebook.updateItemScore}), so this observer fires far more often
 * (on every single grade entry, not just when a student crosses into
 * passing) and relies on {@link CertifyMeService#checkAndIssueIfPassing}
 * to do the actual pass/fail computation and de-duplication.
 *
 * The student id and site id are not exposed as structured Event fields;
 * they're encoded in the event's resource reference string by
 * {@code gradebookng}'s EventHelper as
 * {@code /gradebookng/<gradebookId>/<assignmentId>/<studentUid>/<grade>/<gsr>/<role>}.
 * This parsing is inherently coupled to that internal format and could break
 * across Sakai versions - flagged here rather than hidden, the same way the
 * Open edX plugin's signal handler logs and fails closed on an unexpected
 * event payload shape instead of crashing.
 */
@Slf4j
public class CertifyMeGradeObserver implements Observer {

    private static final String UPDATE_GRADE_EVENT = "gradebook.updateItemScore";
    private static final String OVERRIDE_COURSE_GRADE_EVENT = "gradebook.overrideCourseGrade";

    @Setter
    private EventTrackingService eventTrackingService;
    @Setter
    private CertifyMeService certifyMeService;

    /** Called by Spring after all properties are set - registers this observer with the kernel. */
    public void init() {
        eventTrackingService.addLocalObserver(this);
        log.info("CertifyMe grade observer registered with EventTrackingService");
    }

    public void destroy() {
        eventTrackingService.deleteObserver(this);
    }

    @Override
    public void update(Observable observable, Object arg) {
        if (!(arg instanceof Event)) {
            return;
        }
        Event event = (Event) arg;
        String eventType = event.getEvent();
        if (!UPDATE_GRADE_EVENT.equals(eventType) && !OVERRIDE_COURSE_GRADE_EVENT.equals(eventType)) {
            return;
        }

        String siteId = event.getContext();
        String studentUid = extractStudentUid(event.getResource());

        if (siteId == null || studentUid == null) {
            log.warn("Could not resolve site/student from CertifyMe-relevant event resource '{}'; skipping",
                    event.getResource());
            return;
        }

        try {
            certifyMeService.checkAndIssueIfPassing(studentUid, siteId);
        } catch (Exception e) {
            // Fail closed, same principle as the Open edX signal handler: a
            // problem here must never break grade saving for the instructor.
            log.error("CertifyMe grade-check failed for user {} site {}: {}", studentUid, siteId, e.getMessage(), e);
        }
    }

    private String extractStudentUid(String resource) {
        if (resource == null) {
            return null;
        }
        String[] parts = resource.split("/");
        // "/gradebookng/<gradebookId>/<assignmentId>/<studentUid>/..." -> index 4 after split.
        if (parts.length > 4) {
            return parts[4];
        }
        return null;
    }
}
