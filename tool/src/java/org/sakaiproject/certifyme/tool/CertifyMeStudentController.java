package org.sakaiproject.certifyme.tool;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import org.sakaiproject.certifyme.api.CertifyMeCertificateInfo;
import org.sakaiproject.certifyme.api.CertifyMeService;
import org.sakaiproject.component.cover.ComponentManager;
import org.sakaiproject.tool.cover.SessionManager;

/**
 * Learner-facing pages: "my certificates" (mirrors my_certificates.html) and
 * the public verify page (mirrors verify_certificate.html) - shows the local
 * issuance record only, same as the Open edX plugin, since CertifyMe has no
 * confirmed status-check endpoint to round-trip against live.
 */
@Controller
public class CertifyMeStudentController {

    private CertifyMeService certifyMeService() {
        return (CertifyMeService) ComponentManager.get(CertifyMeService.class);
    }

    @RequestMapping(value = "/certificates.htm", method = RequestMethod.GET)
    public String myCertificates(Model model) {
        String userId = SessionManager.getCurrentSessionUserId();
        model.addAttribute("certificates", certifyMeService().getCertificatesForUser(userId));
        return "my-certificates";
    }

    @RequestMapping(value = "/verify/{certificateRecordId}.htm", method = RequestMethod.GET)
    public String verify(@PathVariable("certificateRecordId") String certificateRecordId, Model model) {
        CertifyMeCertificateInfo info = certifyMeService().getCertificateById(certificateRecordId);
        model.addAttribute("certificate", info);
        return "verify";
    }
}
