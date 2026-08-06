package com.hrsaas.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@Service
public class MailService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(MailService.class);

    // Brand palette
    private static final String COLOR_PRIMARY = "#2E86DE";      // main blue
    private static final String COLOR_PRIMARY_DARK = "#1B5FA8"; // header/button hover-ish shade
    private static final String COLOR_BG = "#EAF4FF";           // light blue page background
    private static final String COLOR_CARD = "#FFFFFF";         // white card
    private static final String COLOR_TEXT = "#2C3E50";         // body text
    private static final String COLOR_MUTED = "#6B7A8F";        // footer / muted text
    private static final String COLOR_BORDER = "#D6E9FA";       // subtle border

    private final RestTemplate restTemplate;

    @Value("${app.mail.from}")
    private String fromAddress;

    @Value("${app.frontend.base-url}")
    private String frontendBaseUrl;

    @Value("${app.brevo.api-key}")
    private String brevoApiKey;

    @Value("${app.brevo.api-url}")
    private String brevoApiUrl;

    public MailService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @Async
    public void sendCompanyWelcomeEmail(String toEmail, String companyName, String companySlug) {
        String subject = "Welcome to HR SaaS, " + companyName;

        String content =
                paragraph("Hi,") +
                paragraph("Your company workspace <strong>" + companyName + "</strong> has been created.") +
                infoBox("Company login identifier (slug)", companySlug) +
                button("Log in to your workspace", frontendBaseUrl + "/login") +
                paragraph("Thanks,<br>The HR SaaS Team");

        send(toEmail, subject, wrapTemplate("Welcome aboard 🎉", content));
    }

    @Async
    public void sendEmployeeInvitation(String toEmail, String firstName, String companyName, String inviteLink) {
        String subject = "You have been invited to join " + companyName + " on HR SaaS";

        String content =
                paragraph("Hi " + firstName + ",") +
                paragraph("You have been added as an employee at <strong>" + companyName + "</strong>.") +
                paragraph("Click below to set your password and activate your account:") +
                button("Activate your account", inviteLink) +
                paragraph("This link expires in <strong>72 hours</strong>.") +
                paragraph("Thanks,<br>The HR SaaS Team");

        send(toEmail, subject, wrapTemplate("You're invited", content));
    }

    @Async
    public void sendLeaveStatusEmail(String toEmail, String firstName, String status, String leaveType) {
        String subject = "Your leave request has been " + status.toLowerCase();

        String content =
                paragraph("Hi " + firstName + ",") +
                paragraph("Your <strong>" + leaveType + "</strong> leave request has been " +
                        "<strong>" + status.toLowerCase() + "</strong>.") +
                paragraph("Thanks,<br>The HR SaaS Team");

        send(toEmail, subject, wrapTemplate("Leave request update", content));
    }

    @Async
    public void sendPasswordResetEmail(String toEmail, String firstName, String resetLink) {
        String subject = "Reset your HR SaaS password";

        String content =
                paragraph("Hi " + firstName + ",") +
                paragraph("We received a request to reset your password. Click below to choose a new one:") +
                button("Reset your password", resetLink) +
                paragraph("This link expires in <strong>1 hour</strong>. If you didn't request this, " +
                        "you can safely ignore this email.") +
                paragraph("Thanks,<br>The HR SaaS Team");

        send(toEmail, subject, wrapTemplate("Password reset", content));
    }

    // ---------- Template helpers ----------

    /**
     * Wraps inner HTML content in the full branded email shell:
     * light blue page background, white card, blue header bar, footer.
     * Uses table-based layout + inline styles for email client compatibility.
     */
    private String wrapTemplate(String headerTitle, String innerContent) {
        return "<!DOCTYPE html>" +
                "<html><head><meta charset=\"UTF-8\">" +
                "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\"></head>" +
                "<body style=\"margin:0;padding:0;background-color:" + COLOR_BG + ";" +
                "font-family:Arial, Helvetica, sans-serif;\">" +
                "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" " +
                "style=\"background-color:" + COLOR_BG + ";padding:32px 16px;\">" +
                "<tr><td align=\"center\">" +
                "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" " +
                "style=\"max-width:520px;background-color:" + COLOR_CARD + ";border-radius:10px;" +
                "overflow:hidden;border:1px solid " + COLOR_BORDER + ";\">" +

                // Header bar
                "<tr><td style=\"background-color:" + COLOR_PRIMARY + ";padding:24px 32px;\">" +
                "<span style=\"font-size:20px;font-weight:bold;color:#FFFFFF;\">HR SaaS</span>" +
                "</td></tr>" +

                // Title row
                "<tr><td style=\"padding:28px 32px 0 32px;\">" +
                "<h1 style=\"margin:0;font-size:20px;color:" + COLOR_TEXT + ";\">" + headerTitle + "</h1>" +
                "</td></tr>" +

                // Body content
                "<tr><td style=\"padding:16px 32px 32px 32px;font-size:15px;line-height:1.6;color:" + COLOR_TEXT + ";\">" +
                innerContent +
                "</td></tr>" +

                // Footer
                "<tr><td style=\"background-color:" + COLOR_BG + ";padding:18px 32px;" +
                "border-top:1px solid " + COLOR_BORDER + ";\">" +
                "<span style=\"font-size:12px;color:" + COLOR_MUTED + ";\">" +
                "This is an automated message from HR SaaS. Please don't reply directly to this email." +
                "</span></td></tr>" +

                "</table>" +
                "</td></tr>" +
                "</table>" +
                "</body></html>";
    }

    private String paragraph(String text) {
        return "<p style=\"margin:0 0 16px 0;\">" + text + "</p>";
    }

    /** A rounded blue call-to-action button (table-based, works in Outlook). */
    private String button(String label, String url) {
        return "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin:8px 0 20px 0;\">" +
                "<tr><td style=\"background-color:" + COLOR_PRIMARY + ";border-radius:6px;\">" +
                "<a href=\"" + url + "\" target=\"_blank\" " +
                "style=\"display:inline-block;padding:12px 24px;font-size:15px;font-weight:bold;" +
                "color:#FFFFFF;text-decoration:none;border-radius:6px;\">" + label + "</a>" +
                "</td></tr></table>" +
                "<p style=\"margin:0 0 16px 0;font-size:12px;color:" + COLOR_MUTED + ";word-break:break-all;\">" +
                "Or copy this link: " + url + "</p>";
    }

    /** A light blue highlighted box for key info like a slug or code. */
    private String infoBox(String label, String value) {
        return "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" " +
                "style=\"margin:8px 0 20px 0;\">" +
                "<tr><td style=\"background-color:" + COLOR_BG + ";border:1px solid " + COLOR_BORDER + ";" +
                "border-radius:6px;padding:14px 18px;\">" +
                "<span style=\"display:block;font-size:12px;color:" + COLOR_MUTED + ";margin-bottom:4px;\">" +
                label + "</span>" +
                "<span style=\"font-size:15px;font-weight:bold;color:" + COLOR_PRIMARY_DARK + ";\">" +
                value + "</span>" +
                "</td></tr></table>";
    }

    // ---------- Sending ----------

    private void send(String toEmail, String subject, String htmlBody) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("api-key", brevoApiKey);
        headers.set("accept", "application/json");

        Map<String, Object> sender = new HashMap<>();
        sender.put("name", "HR SaaS");
        sender.put("email", fromAddress);

        Map<String, Object> recipient = new HashMap<>();
        recipient.put("email", toEmail);

        Map<String, Object> payload = new HashMap<>();
        payload.put("sender", sender);
        payload.put("to", new Object[]{recipient});
        payload.put("subject", subject);
        payload.put("htmlContent", htmlBody);

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(payload, headers);

        log.info("Sending email via Brevo to {} (subject: {})", toEmail, subject);
        try {
            var response = restTemplate.postForEntity(brevoApiUrl, request, String.class);
            log.info("Brevo responded {} for {}: {}", response.getStatusCode(), toEmail, response.getBody());
        } catch (RestClientException e) {
            log.error("Failed to send email via Brevo to {}: {}", toEmail, e.getMessage(), e);
        }
    }
}
