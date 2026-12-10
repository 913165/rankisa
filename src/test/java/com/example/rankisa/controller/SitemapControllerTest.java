package com.example.rankisa.controller;

import com.example.rankisa.catalog.CertificationCatalog;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SitemapControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CertificationCatalog catalog;

    @Test
    void sitemapAndRobotsArePublic() throws Exception {
        var sitemap = mockMvc.perform(get("/sitemap.xml"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/xml"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(sitemap.contains("<loc>https://rankisa.in/</loc>"));
        org.junit.jupiter.api.Assertions.assertTrue(sitemap.contains("<loc>https://rankisa.in/pricing</loc>"));
        for (CertificationCatalog.Certification certification : catalog.all()) {
            org.junit.jupiter.api.Assertions.assertTrue(
                    sitemap.contains("<loc>https://rankisa.in/pricing/" + certification.code() + "</loc>"));
        }
        org.junit.jupiter.api.Assertions.assertFalse(sitemap.contains("/login"));
        org.junit.jupiter.api.Assertions.assertFalse(sitemap.contains("/admin"));
        org.junit.jupiter.api.Assertions.assertFalse(sitemap.contains("/dashboard"));
        org.junit.jupiter.api.Assertions.assertFalse(sitemap.contains("/register"));

        mockMvc.perform(get("/robots.txt"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Sitemap: https://rankisa.in/sitemap.xml")));
    }

    @Test
    void certificationPagesShowTheSharedDetailFormat() throws Exception {
        var cad = mockMvc.perform(get("/pricing/CAD"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(cad.contains("Who it's for"));
        org.junit.jupiter.api.Assertions.assertTrue(cad.contains("Java developers"));
        org.junit.jupiter.api.Assertions.assertTrue(cad.contains("No machine learning background needed."));
        org.junit.jupiter.api.Assertions.assertTrue(cad.contains("Exam blueprint"));
        org.junit.jupiter.api.Assertions.assertTrue(cad.contains("Retrieval-augmented generation (RAG)"));
        org.junit.jupiter.api.Assertions.assertTrue(cad.contains("Deploy a secure, monitored AI backend with Docker"));

        for (CertificationCatalog.Certification certification : catalog.all()) {
            var page = mockMvc.perform(get("/pricing/" + certification.code()))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            org.junit.jupiter.api.Assertions.assertTrue(page.contains("Who it's for"), certification.code());
            org.junit.jupiter.api.Assertions.assertTrue(page.contains("Prerequisites"), certification.code());
            org.junit.jupiter.api.Assertions.assertTrue(page.contains("What's covered"), certification.code());
            org.junit.jupiter.api.Assertions.assertTrue(page.contains("Exam blueprint"), certification.code());
            org.junit.jupiter.api.Assertions.assertTrue(page.contains("What you'll be able to do"), certification.code());
            org.junit.jupiter.api.Assertions.assertFalse(certification.detail().audience().isEmpty(), certification.code());
            org.junit.jupiter.api.Assertions.assertFalse(certification.detail().topics().isEmpty(), certification.code());
        }
    }

    @Test
    void homePageShowsFourCertificationsWithCadInPlaceOfArchitect() throws Exception {
        var page = mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        int listStart = page.indexOf("home-cert-list");
        int listEnd = page.indexOf("home-cert-view-all");
        var home = page.substring(listStart, listEnd);
        org.junit.jupiter.api.Assertions.assertEquals(4, home.split("class=\"home-cert\"", -1).length - 1);
        org.junit.jupiter.api.Assertions.assertTrue(home.contains("Certified AI Associate (CAA)"));
        org.junit.jupiter.api.Assertions.assertTrue(home.contains("Certified AI Software Developer (CAD)"));
        org.junit.jupiter.api.Assertions.assertTrue(home.contains("Certified Generative AI Specialist (CGAS)"));
        org.junit.jupiter.api.Assertions.assertTrue(home.contains("Certified Agentic AI Specialist (CAAIS)"));
        org.junit.jupiter.api.Assertions.assertFalse(home.contains("Certified AI Architect (CAIA)"));
        int cad = home.indexOf("Certified AI Software Developer (CAD)");
        int associate = home.indexOf("Certified AI Associate (CAA)");
        int generative = home.indexOf("Certified Generative AI Specialist (CGAS)");
        org.junit.jupiter.api.Assertions.assertTrue(associate < cad && cad < generative);
    }
}
