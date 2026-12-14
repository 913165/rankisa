package com.example.rankisa.service;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmailServiceWelcomeTest {
    @Test
    void welcomeEmailUsesTheHtmlLayout() throws Exception {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(message);
        EmailService emailService = new EmailService(mailSender, "help@rankisa.in", "https://rankisa.in");

        emailService.sendWelcome("ada@example.com", "Ada <b>");

        verify(mailSender).send(message);
        message.saveChanges();
        Assertions.assertEquals("Welcome to RANKISA", message.getSubject());
        String html = htmlPart(message.getContent());
        Assertions.assertNotNull(html);
        Assertions.assertTrue(html.contains("Welcome aboard, Ada &lt;b&gt;!"));
        Assertions.assertTrue(html.contains("https://rankisa.in/login"));
        Assertions.assertTrue(html.contains("https://rankisa.in/pricing/CAD"));
        Assertions.assertTrue(html.contains("https://rankisa.in/pricing/CAA"));
        Assertions.assertTrue(html.contains("Get started in 3 steps"));
        Assertions.assertTrue(html.contains("ada@example.com"));
        Assertions.assertTrue(html.contains("mailto:help@rankisa.in"));
        Assertions.assertFalse(html.contains("{{firstName}}"));
        Assertions.assertFalse(html.contains("{{baseUrl}}"));
    }

    @Test
    void newAccountNoticeGoesToTheSendingMailbox() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        EmailService emailService = new EmailService(mailSender, "help@rankisa.in", "https://rankisa.in");
        ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);

        emailService.notifyNewAccount("Ada", "Lovelace", "ada@example.com");

        verify(mailSender).send(message.capture());
        Assertions.assertArrayEquals(new String[] {"help@rankisa.in"}, message.getValue().getTo());
        Assertions.assertEquals("New RANKISA account: Ada Lovelace", message.getValue().getSubject());
        Assertions.assertTrue(message.getValue().getText().contains("ada@example.com"));
        Assertions.assertFalse(message.getValue().getText().toLowerCase(java.util.Locale.ROOT).contains("password"));
    }

    private static String htmlPart(Object content) throws Exception {
        if (!(content instanceof MimeMultipart multipart)) {
            throw new AssertionError("Welcome email is missing the HTML part.");
        }
        for (int index = 0; index < multipart.getCount(); index++) {
            var part = multipart.getBodyPart(index);
            if (part.isMimeType("text/html")) {
                return part.getContent().toString();
            }
            if (part.getContent() instanceof MimeMultipart nested) {
                String found = htmlPart(nested);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
