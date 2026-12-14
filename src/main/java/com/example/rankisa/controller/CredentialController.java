package com.example.rankisa.controller;

import com.example.rankisa.catalog.CertificationCatalog;
import com.example.rankisa.service.CredentialService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;

@Controller
public class CredentialController {
    private final CredentialService credentialService;
    private final CertificationCatalog catalog;

    public CredentialController(CredentialService credentialService, CertificationCatalog catalog) {
        this.credentialService = credentialService;
        this.catalog = catalog;
    }

    @ModelAttribute("certifications")
    public List<CertificationCatalog.Certification> certifications() {
        return catalog.all();
    }

    @GetMapping("/credentials/{certificateId}")
    public ModelAndView credential(@PathVariable String certificateId) {
        ModelAndView view = new ModelAndView("credential");
        var credential = credentialService.findPublic(certificateId);
        if (credential.isEmpty()) {
            view.setStatus(HttpStatus.NOT_FOUND);
            view.addObject("verified", false);
            return view;
        }
        var found = credential.get();
        view.setStatus(HttpStatus.OK);
        view.addObject("verified", !found.expired());
        view.addObject("credential", found);
        return view;
    }
}
