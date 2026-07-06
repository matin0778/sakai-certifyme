package org.sakaiproject.certifyme.tool;

import javax.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import org.sakaiproject.certifyme.api.CertifyMeConfig;
import org.sakaiproject.certifyme.api.CertifyMeServer;
import org.sakaiproject.component.cover.ComponentManager;
import org.sakaiproject.certifyme.api.CertifyMeService;
import org.sakaiproject.tool.cover.SessionManager;

/**
 * Admin configuration page - mirrors the Django admin
 * CertifyMeConfiguration form in the Open edX plugin. Platform/site admins
 * only; access control is left to Sakai's own "certifyme.admin" function
 * permission (declared in sakai.certifyme.xml), checked at the site-tool
 * level by Sakai itself rather than re-implemented here.
 */
@Controller
public class CertifyMeConfigController {

    private CertifyMeService certifyMeService() {
        return (CertifyMeService) ComponentManager.get(CertifyMeService.class);
    }

    @RequestMapping(value = "/config.htm", method = RequestMethod.GET)
    public String showConfig(Model model) {
        model.addAttribute("config", certifyMeService().getConfiguration());
        model.addAttribute("servers", CertifyMeServer.values());
        return "config";
    }

    @RequestMapping(value = "/config.htm", method = RequestMethod.POST)
    public String saveConfig(@ModelAttribute("config") CertifyMeConfig config, HttpServletRequest request, Model model) {
        String currentUserId = SessionManager.getCurrentSessionUserId();
        certifyMeService().saveConfiguration(config, currentUserId);
        model.addAttribute("config", certifyMeService().getConfiguration());
        model.addAttribute("servers", CertifyMeServer.values());
        model.addAttribute("saved", true);
        return "config";
    }
}
