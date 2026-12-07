package com.example.rankisa.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Service
public class EmailService {
    private final JavaMailSender mailSender;
    private final String senderAddress;

    public EmailService(JavaMailSender mailSender,
                        @Value("${rankisa.mail.from}") String senderAddress) {
        this.mailSender = mailSender;
        this.senderAddress = senderAddress;
    }

    public void send(String recipient, String subject, String body) {
        if (recipient == null || recipient.isBlank()
                || subject == null || subject.isBlank()
                || body == null || body.isBlank()) {
            throw new IllegalArgumentException("Recipient, subject, and message body are required.");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(senderAddress);
        message.setTo(recipient.trim());
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);
    }

    public void sendWelcome(String recipient, String firstName) {
        String subject = "Welcome to RANKISA";
        String body = "Hello " + firstName + ",\n\n"
                + "Welcome to RANKISA! Your account has been created successfully.\n"
                + "Sign in to explore certifications and begin your learning journey.\n\n"
                + "Regards,\n"
                + "RANKISA Admin";
        send(recipient, subject, body);
    }

    public void sendCertificate(String recipient, String learnerName, String certificationTitle,
                                String certificateUrl, String certificateId) {
        sendCertificateEmail(recipient, learnerName, certificationTitle, certificateUrl, certificateId, true);
    }

    public void sendIssuedCertificate(String recipient, String recipientName, String certificationTitle,
                                      String certificateUrl, String certificateId) {
        sendCertificateEmail(recipient, recipientName, certificationTitle, certificateUrl, certificateId, false);
    }

    private void sendCertificateEmail(String recipient, String recipientName, String certificationTitle,
                                      String certificateUrl, String certificateId, boolean passedExam) {
        if (certificateUrl == null || certificateUrl.isBlank()) {
            throw new IllegalArgumentException("Certificate download link is required.");
        }
        try {
            var message = mailSender.createMimeMessage();
            var helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(senderAddress);
            helper.setTo(recipient.trim());
            helper.setSubject("Your RANKISA certificate: " + certificationTitle);
            String certificateNotice = passedExam
                    ? "Congratulations on passing " + certificationTitle
                    : "Your " + certificationTitle + " certificate has been issued";
            String text = "Hello " + recipientName + ",\n\n"
                    + certificateNotice + "! Use the link below to view and download your certificate:\n"
                    + certificateUrl + "\n\n"
                    + "Certificate ID: " + certificateId + "\n\n"
                    + "Regards,\nRANKISA Admin";
            String html = "<p>Hello " + org.springframework.web.util.HtmlUtils.htmlEscape(recipientName) + ",</p>"
                    + "<p>" + org.springframework.web.util.HtmlUtils.htmlEscape(certificateNotice)
                    + "! Use the link below to view and download your certificate:</p>"
                    + "<p><a href=\"" + org.springframework.web.util.HtmlUtils.htmlEscape(certificateUrl)
                    + "\">View / Download Certificate</a></p>"
                    + "<p>Certificate ID: " + org.springframework.web.util.HtmlUtils.htmlEscape(certificateId)
                    + "</p><p>Regards,<br>RANKISA Admin</p>";
            helper.setText(text, html);
            mailSender.send(message);
        } catch (jakarta.mail.MessagingException exception) {
            throw new MailPreparationException("Could not prepare the certificate email.", exception);
        }
    }

    public static class MailPreparationException extends RuntimeException {
        public MailPreparationException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
