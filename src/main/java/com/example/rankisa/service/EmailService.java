package com.example.rankisa.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Service
public class EmailService {
    private final JavaMailSender mailSender;
    private final String senderAddress;
    private final String publicBaseUrl;
    private final String welcomeTemplate;

    public EmailService(JavaMailSender mailSender,
                        @Value("${rankisa.mail.from}") String senderAddress,
                        @Value("${rankisa.public-base-url:http://localhost:8080}") String publicBaseUrl) {
        this.mailSender = mailSender;
        this.senderAddress = senderAddress;
        this.publicBaseUrl = publicBaseUrl.trim().replaceAll("/+$", "");
        try {
            this.welcomeTemplate = new String(
                    new ClassPathResource("mail/welcome.html").getContentAsByteArray(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Welcome email template is missing.", exception);
        }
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

    public void notifyNewAccount(String firstName, String lastName, String email) {
        send(senderAddress,
                "New RANKISA account: " + firstName + " " + lastName,
                "A new learner account was created.\n\n"
                        + "Name: " + firstName + " " + lastName + "\n"
                        + "Email: " + email.trim() + "\n");
    }

    public void sendWelcome(String recipient, String firstName) {
        String normalizedRecipient = recipient.trim();
        String text = "Hello " + firstName + ",\n\n"
                + "Your RANKISA account is ready. Pick a certification, grab the study guide, "
                + "and start building confidence in your AI skills.\n\n"
                + "Sign in: " + publicBaseUrl + "/login\n"
                + "Certifications: " + publicBaseUrl + "/pricing\n\n"
                + "Questions? Reply to this email or write to " + senderAddress + ".\n\n"
                + "Wishing you success,\nTeam RANKISA";
        String html = welcomeTemplate
                .replace("{{firstName}}", HtmlUtils.htmlEscape(firstName))
                .replace("{{email}}", HtmlUtils.htmlEscape(normalizedRecipient))
                .replace("{{baseUrl}}", publicBaseUrl)
                .replace("{{supportEmail}}", HtmlUtils.htmlEscape(senderAddress));
        try {
            var message = mailSender.createMimeMessage();
            var helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(senderAddress);
            helper.setTo(normalizedRecipient);
            helper.setSubject("Welcome to RANKISA");
            helper.setText(text, html);
            mailSender.send(message);
        } catch (jakarta.mail.MessagingException exception) {
            throw new MailSendException("Could not prepare the welcome email.", exception);
        }
    }

    public void sendPasswordReset(String recipient, String firstName, String resetUrl) {
        String subject = "Reset your RANKISA password";
        String body = "Hello " + firstName + ",\n\n"
                + "We received a request to reset your RANKISA password.\n"
                + "Open this link within 60 minutes to choose a new password:\n"
                + resetUrl + "\n\n"
                + "If you did not ask for this, you can ignore this email. Your password will stay the same.\n\n"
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

    public void sendInvoice(String recipient, String customerName, InvoiceService.Invoice invoice) {
        try {
            var message = mailSender.createMimeMessage();
            var helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(senderAddress);
            helper.setTo(recipient.trim());
            helper.setSubject("Your RANKISA exam invoice: " + invoice.invoiceNumber());
            String escapedName = org.springframework.web.util.HtmlUtils.htmlEscape(customerName);
            String escapedTitle = org.springframework.web.util.HtmlUtils.htmlEscape(invoice.certificationTitle());
            String text = "Hello " + customerName + ",\n\n"
                    + "Payment for " + invoice.certificationTitle() + " is confirmed.\n"
                    + "Invoice: " + invoice.invoiceNumber() + "\n"
                    + "Actual Exam Price (Base Price): INR " + invoice.taxableAmount().toPlainString() + "\n"
                    + "GST (18%): INR " + invoice.gstAmount().toPlainString() + "\n"
                    + "Total Price (Including GST): INR " + invoice.totalAmount().toPlainString() + "\n\n"
                    + "The invoice is attached to this email.\n\nRegards,\nRANKISA Admin";
            String html = "<p>Hello " + escapedName + ",</p><p>Payment for "
                    + escapedTitle + " is confirmed. Your invoice is attached.</p>"
                    + "<p><strong>Invoice:</strong> "
                    + org.springframework.web.util.HtmlUtils.htmlEscape(invoice.invoiceNumber()) + "<br>"
                    + "Actual Exam Price (Base Price): INR " + invoice.taxableAmount().toPlainString() + "<br>"
                    + "GST (18%): INR " + invoice.gstAmount().toPlainString() + "<br>"
                    + "<strong>Total Price (Including GST): INR " + invoice.totalAmount().toPlainString()
                    + "</strong></p><p>Regards,<br>RANKISA Admin</p>";
            helper.setText(text, html);
            helper.addAttachment(invoice.invoiceNumber() + ".pdf", new ByteArrayResource(invoice.pdfBytes()));
            mailSender.send(message);
        } catch (jakarta.mail.MessagingException exception) {
            throw new MailPreparationException("Could not prepare the invoice email.", exception);
        }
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
                    + "Certificate ID: " + certificateId + "\n"
                    + (passedExam ? "" : "Anyone can confirm it here:\n" + credentialUrl(certificateId) + "\n"
                    + "Use that link as the credential URL on LinkedIn.\n"
                    + "The credential is valid for 3 years from the issue date.\n")
                    + "\nRegards,\nRANKISA Admin";
            String html = "<p>Hello " + org.springframework.web.util.HtmlUtils.htmlEscape(recipientName) + ",</p>"
                    + "<p>" + org.springframework.web.util.HtmlUtils.htmlEscape(certificateNotice)
                    + "! Use the link below to view and download your certificate:</p>"
                    + "<p><a href=\"" + org.springframework.web.util.HtmlUtils.htmlEscape(certificateUrl)
                    + "\">View / Download Certificate</a></p>"
                    + "<p>Certificate ID: " + org.springframework.web.util.HtmlUtils.htmlEscape(certificateId)
                    + "</p>"
                    + (passedExam ? "" : "<p>Anyone can confirm this credential here:<br><a href=\""
                    + org.springframework.web.util.HtmlUtils.htmlEscape(credentialUrl(certificateId))
                    + "\">" + org.springframework.web.util.HtmlUtils.htmlEscape(credentialUrl(certificateId))
                    + "</a><br>Use that link as the credential URL on LinkedIn. "
                    + "The credential is valid for 3 years from the issue date.</p>")
                    + "<p>Regards,<br>RANKISA Admin</p>";
            helper.setText(text, html);
            mailSender.send(message);
        } catch (jakarta.mail.MessagingException exception) {
            throw new MailPreparationException("Could not prepare the certificate email.", exception);
        }
    }

    private String credentialUrl(String certificateId) {
        return publicBaseUrl + "/credentials/" + certificateId;
    }

    public static class MailPreparationException extends RuntimeException {
        public MailPreparationException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
