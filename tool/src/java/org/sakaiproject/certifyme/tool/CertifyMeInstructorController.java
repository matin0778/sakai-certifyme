package org.sakaiproject.certifyme.tool;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;

import org.sakaiproject.certifyme.api.CertifyMeService;
import org.sakaiproject.component.cover.ComponentManager;
import org.sakaiproject.tool.cover.ToolManager;

/**
 * Instructor tools page: view every issuance record for the current site,
 * manually issue for one user, bulk-issue for the whole roster, and retry
 * failed records - the Sakai analogue of instructor_tools.html /
 * views/instructor.py in the Open edX plugin.
 *
 * Access is expected to be gated by the "certifyme.instructor" function via
 * Sakai's own permission model at the tool-placement level; this controller
 * does not re-check course-staff role itself.
 *
 * Live-tested finding: the portal's first forward into a freshly-clicked
 * tool placement carries an empty tool path ("" - see ActiveToolComponent's
 * WrappedRequest.getPathInfo(), which returns the toolPathInfo the portal
 * computed, empty for a bare placement URL with no trailing segments). The
 * container's own welcome-file-list (instructor.htm) never applies here,
 * since that only fires for a fresh top-level request, not an internal
 * forward already inside a dispatched servlet - so without an explicit
 * mapping for "" the very first click on the tool 404s even though every
 * other page works.
 *
 * Second live-tested finding: rendering a JSP view directly in response to
 * that empty-path request (i.e. returning "instructor" straight from a ""
 * mapping) crashes Jasper with a StringIndexOutOfBoundsException inside
 * JspUtil.makeJavaIdentifier - the wrapped request's getServletPath() is
 * hardcoded to "" by ActiveToolComponent.WrappedRequest, and something in
 * Jasper's class-name derivation for the forwarded JSP consumes that empty
 * value instead of the actual forward target path. Redirecting instead of
 * forwarding sidesteps it entirely: the browser makes a fresh top-level
 * request back through the portal with an explicit "/instructor.htm"
 * segment, which is the exact same request shape already proven to render
 * correctly (portal round-trip to a named .htm page).
 */
@Controller
public class CertifyMeInstructorController {

    private CertifyMeService certifyMeService() {
        return (CertifyMeService) ComponentManager.get(CertifyMeService.class);
    }

    private String currentSiteId() {
        return ToolManager.getCurrentPlacement().getContext();
    }

    @RequestMapping(value = {"", "/"}, method = RequestMethod.GET)
    public String root() {
        return "redirect:/instructor.htm";
    }

    @RequestMapping(value = "/instructor.htm", method = RequestMethod.GET)
    public String list(Model model) {
        String siteId = currentSiteId();
        model.addAttribute("siteId", siteId);
        model.addAttribute("certificates", certifyMeService().getCertificatesForSite(siteId));
        return "instructor";
    }

    @RequestMapping(value = "/instructor/issue.htm", method = RequestMethod.POST)
    public String issue(@RequestParam("userId") String userId, Model model) {
        certifyMeService().issueCertificateForUser(userId, currentSiteId());
        return "redirect:/instructor.htm";
    }

    @RequestMapping(value = "/instructor/bulk-issue.htm", method = RequestMethod.POST)
    public String bulkIssue(Model model) {
        certifyMeService().bulkIssueForSite(currentSiteId());
        return "redirect:/instructor.htm";
    }

    @RequestMapping(value = "/instructor/retry.htm", method = RequestMethod.POST)
    public String retry(@RequestParam("certificateRecordId") String certificateRecordId, Model model) {
        certifyMeService().retryCertificate(certificateRecordId);
        return "redirect:/instructor.htm";
    }
}
