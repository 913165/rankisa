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
}
