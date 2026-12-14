package com.example.rankisa.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Service
public class CertificateTemplateService {
    private static final String PARAMS_SCRIPT = "const params = new URLSearchParams(location.search);";
    private final String template;

    public CertificateTemplateService() {
        try (var input = new ClassPathResource("certificates/rankisa_certificate.html").getInputStream()) {
            template = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not load the RANKISA certificate HTML template.", exception);
        }
        if (!template.contains(PARAMS_SCRIPT)) {
            throw new IllegalStateException("The RANKISA certificate template is missing its data initialization script.");
        }
    }

    public String render(String learnerName, String certificationTitle, String certificateId) {
        return render(learnerName, certificationTitle, certificateId, java.time.LocalDate.now());
    }

    public String render(String learnerName, String certificationTitle, String certificateId,
                         java.time.LocalDate issuedOn) {
        String query = "name=" + encode(learnerName)
                + "&course=" + encode(certificationTitle)
                + "&date=" + encode(CredentialService.formatDate(issuedOn))
                + "&expires=" + encode(CredentialService.formatDate(CredentialService.expiresOn(issuedOn)))
                + "&id=" + encode(certificateId);
        return template.replace(PARAMS_SCRIPT,
                "const params = new URLSearchParams(\"" + query + "\");");
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
