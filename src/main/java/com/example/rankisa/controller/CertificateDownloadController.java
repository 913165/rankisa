package com.example.rankisa.controller;

import com.example.rankisa.catalog.CertificationCatalog;
import com.example.rankisa.service.CertificateLinkService;
import com.example.rankisa.service.CertificateTemplateService;
import com.example.rankisa.service.AdminIssuedCertificateService;
import com.example.rankisa.service.ExamSimulationService;
import com.example.rankisa.service.CredentialService;
import com.example.rankisa.service.UserAccountService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;

@Controller
public class CertificateDownloadController {
    private final CertificateLinkService certificateLinkService;
    private final AdminIssuedCertificateService adminIssuedCertificateService;
    private final ExamSimulationService simulationService;
    private final CertificateTemplateService certificateTemplateService;
    private final UserAccountService userAccountService;
    private final CertificationCatalog certificationCatalog;

    public CertificateDownloadController(CertificateLinkService certificateLinkService,
                                         AdminIssuedCertificateService adminIssuedCertificateService,
                                         ExamSimulationService simulationService,
                                         CertificateTemplateService certificateTemplateService,
                                         UserAccountService userAccountService,
                                         CertificationCatalog certificationCatalog) {
        this.certificateLinkService = certificateLinkService;
        this.adminIssuedCertificateService = adminIssuedCertificateService;
        this.simulationService = simulationService;
        this.certificateTemplateService = certificateTemplateService;
        this.userAccountService = userAccountService;
        this.certificationCatalog = certificationCatalog;
    }

    @GetMapping("/certificates/{token}")
    public ResponseEntity<String> downloadCertificate(@PathVariable String token) {
        var simulationId = certificateLinkService.findSimulationId(token);
        if (simulationId.isEmpty()) {
            var issuedCertificate = adminIssuedCertificateService.findByToken(token);
            if (issuedCertificate.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            var issued = issuedCertificate.get();
            var certification = certificationCatalog.require(issued.examCode());
            LocalDate issuedOn = Instant.ofEpochMilli(issued.createdAt())
                    .atZone(CredentialService.ZONE).toLocalDate();
            String certificate = certificateTemplateService.render(
                    issued.fullName(), certification.title(), issued.certificateId(), issuedOn);
            return ResponseEntity.ok()
                    .contentType(new MediaType("text", "html", StandardCharsets.UTF_8))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"rankisa-"
                            + certification.code().toLowerCase(java.util.Locale.ROOT) + "-certificate.html\"")
                    .body(certificate);
        }
        var simulation = simulationService.findById(simulationId.getAsLong());
        if (simulation.isEmpty() || !"COMPLETED".equals(simulation.get().status())
                || !simulationService.result(simulation.get()).passed()) {
            return ResponseEntity.notFound().build();
        }

        var certification = certificationCatalog.require(simulation.get().examCode());
        String certificateId = "RKS-" + certification.code() + "-" + simulation.get().id();
        String certificate = certificateTemplateService.render(
                userAccountService.fullName(simulation.get().username()), certification.title(), certificateId);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "html", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"rankisa-"
                        + certification.code().toLowerCase(java.util.Locale.ROOT) + "-certificate.html\"")
                .body(certificate);
    }
}
