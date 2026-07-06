package org.sakaiproject.certifyme.impl;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.Before;
import org.junit.Test;

import org.sakaiproject.certifyme.api.CertifyMeService;
import org.sakaiproject.event.api.Event;
import org.sakaiproject.event.api.EventTrackingService;

/**
 * Regression tests for the resource-string parsing that a live-testing
 * session against a real Sakai gradebook proved was wrong on the first
 * attempt: the event is prefixed "/gradebook/", not "/gradebookng/", and
 * event.getContext() is never populated for this event (GradingServiceImpl
 * always posts it via the newEvent(event, resource, modify) overload, which
 * hardcodes a null context) - so the site id has to come from the resource
 * string too, not from the event's context.
 */
public class CertifyMeGradeObserverTest {

    private CertifyMeService certifyMeService;
    private CertifyMeGradeObserver observer;

    @Before
    public void setUp() {
        certifyMeService = mock(CertifyMeService.class);
        observer = new CertifyMeGradeObserver();
        observer.setEventTrackingService(mock(EventTrackingService.class));
        observer.setCertifyMeService(certifyMeService);
    }

    @Test
    public void realGradebookEvent_triggersCheckWithSiteAndStudentFromResource() {
        Event event = mockEvent("gradebook.updateItemScore",
                "/gradebook/certifyme-test-course-1/CertifyMe Test Assignment/admin/95.0/student");

        observer.update(null, event);

        verify(certifyMeService, times(1)).checkAndIssueIfPassing(eq("admin"), eq("certifyme-test-course-1"));
    }

    @Test
    public void assignmentNameContainingSlashes_stillResolvesCorrectly() {
        Event event = mockEvent("gradebook.updateItemScore",
                "/gradebook/some-site/Unit 1 / Quiz A/jdoe/88.5/student");

        observer.update(null, event);

        verify(certifyMeService, times(1)).checkAndIssueIfPassing(eq("jdoe"), eq("some-site"));
    }

    @Test
    public void overrideCourseGradeEvent_isAlsoHandled() {
        Event event = mockEvent("gradebook.overrideCourseGrade",
                "/gradebook/some-site/Course Grade/jdoe/A/student");

        observer.update(null, event);

        verify(certifyMeService, times(1)).checkAndIssueIfPassing(eq("jdoe"), eq("some-site"));
    }

    @Test
    public void unrelatedEventType_isIgnored() {
        Event event = mockEvent("content.read", "/content/group/some-site/file.txt");

        observer.update(null, event);

        verify(certifyMeService, never()).checkAndIssueIfPassing(any(), any());
    }

    @Test
    public void nonEventArgument_isIgnoredWithoutError() {
        observer.update(null, "not an event");

        verify(certifyMeService, never()).checkAndIssueIfPassing(any(), any());
    }

    @Test
    public void malformedResource_isSkippedWithoutThrowing() {
        Event event = mockEvent("gradebook.updateItemScore", "not-a-real-resource");

        observer.update(null, event);

        verify(certifyMeService, never()).checkAndIssueIfPassing(any(), any());
    }

    @Test
    public void exceptionFromCheckAndIssueIfPassing_isSwallowed() {
        Event event = mockEvent("gradebook.updateItemScore",
                "/gradebook/some-site/Assignment/jdoe/50.0/student");
        org.mockito.Mockito.doThrow(new RuntimeException("boom"))
                .when(certifyMeService).checkAndIssueIfPassing(any(), any());

        // Must not propagate - a CertifyMe failure must never break grade saving.
        observer.update(null, event);

        verify(certifyMeService, times(1)).checkAndIssueIfPassing(eq("jdoe"), eq("some-site"));
    }

    private Event mockEvent(String eventType, String resource) {
        Event event = mock(Event.class);
        when(event.getEvent()).thenReturn(eventType);
        when(event.getResource()).thenReturn(resource);
        when(event.getContext()).thenReturn(null);
        return event;
    }
}
