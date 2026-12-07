package com.rentaly.shared.mail;

import com.rentaly.shared.exception.BusinessException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

/**
 * Sends transactional email for Rentaly. Currently only registration OTPs.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final boolean enabled;
    private final String from;
    private final String username;

    public EmailService(
            JavaMailSender mailSender,
            @Value("${rentaly.mail.enabled:true}") boolean enabled,
            @Value("${rentaly.mail.from:}") String from,
            @Value("${spring.mail.username:}") String username
    ) {
        this.mailSender = mailSender;
        this.enabled = enabled;
        this.from = from;
        this.username = username;
    }

    /**
     * Sends the 6-digit OTP to the customer. When mail is disabled (for local
     * development or tests) the code is logged instead so the flow still works.
     */
    public void sendOtpEmail(String to, String fullName, String otp, int expiryMinutes) {
        if (!enabled) {
            log.warn("Mail is disabled. OTP for {} is {} (valid for {} minutes).", to, otp, expiryMinutes);
            return;
        }

        String fromAddress = (from == null || from.isBlank()) ? username : from;
        if (fromAddress == null || fromAddress.isBlank()) {
            throw new BusinessException(
                    "Email is not configured. Set MAIL_USERNAME and MAIL_PASSWORD, then try again.");
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(to);
            helper.setSubject("Your Rentaly verification code");
            helper.setText(buildOtpEmail(fullName, otp, expiryMinutes), true);
            mailSender.send(message);
            log.info("Sent registration OTP email to {}", to);
        } catch (MessagingException | MailException ex) {
            log.error("Failed to send registration OTP email to {}", to, ex);
            throw new BusinessException(
                    "We could not send the verification email. Please check the mail settings and try again.");
        }
    }

    private String buildOtpEmail(String fullName, String otp, int expiryMinutes) {
        String safeName = HtmlUtils.htmlEscape(fullName == null || fullName.isBlank() ? "there" : fullName);
        return """
                <!DOCTYPE html>
                <html lang="en">
                <body style="margin:0;padding:0;background:#f1f5f9;font-family:Arial,Helvetica,sans-serif;color:#0f172a;">
                  <div style="max-width:520px;margin:32px auto;background:#ffffff;border-radius:16px;padding:32px;border:1px solid #e2e8f0;">
                    <h1 style="margin:0 0 8px;font-size:22px;color:#1d4ed8;">Rentaly</h1>
                    <p style="margin:0 0 20px;font-size:15px;color:#475569;">Verify your email to finish creating your account.</p>
                    <p style="margin:0 0 8px;font-size:15px;">Hi %s,</p>
                    <p style="margin:0 0 20px;font-size:15px;color:#475569;">Use the verification code below. It expires in %d minutes.</p>
                    <div style="margin:0 0 20px;padding:16px;text-align:center;background:#eff6ff;border-radius:12px;border:1px dashed #93c5fd;">
                      <span style="font-size:32px;font-weight:700;letter-spacing:8px;color:#1d4ed8;">%s</span>
                    </div>
                    <p style="margin:0 0 8px;font-size:13px;color:#64748b;">If you did not request this code, you can safely ignore this email.</p>
                    <p style="margin:24px 0 0;font-size:13px;color:#94a3b8;">Your Journey, Your Car, Your Way.</p>
                  </div>
                </body>
                </html>
                """.formatted(safeName, expiryMinutes, otp);
    }
}
