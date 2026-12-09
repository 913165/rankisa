package com.example.rankisa.controller;

import com.example.rankisa.catalog.CertificationCatalog;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class SitemapController {
    private static final String SITE = "https://rankisa.in";
    private final CertificationCatalog catalog;

    public SitemapController(CertificationCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping(value = "/sitemap.xml", produces = MediaType.APPLICATION_XML_VALUE)
    @ResponseBody
    public String sitemap() {
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        append(xml, SITE + "/");
        append(xml, SITE + "/pricing");
        for (CertificationCatalog.Certification certification : catalog.all()) {
            append(xml, SITE + "/pricing/" + certification.code());
        }
        xml.append("</urlset>\n");
        return xml.toString();
    }

    private static void append(StringBuilder xml, String location) {
        xml.append("  <url><loc>").append(location).append("</loc></url>\n");
    }
}
