package com.warehouse.inventory.service;

import com.warehouse.inventory.entity.Role;
import com.warehouse.inventory.entity.User;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final String fromAddress;
    private final String frontendUrl;

    public EmailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${spring.mail.username:}") String fromAddress,
            @Value("${app.frontend.url:http://localhost:4200}") String frontendUrl
    ) {
        this.mailSender = mailSenderProvider.getIfAvailable();
        this.fromAddress = fromAddress;
        this.frontendUrl = frontendUrl.endsWith("/") ? frontendUrl.substring(0, frontendUrl.length() - 1) : frontendUrl;
    }

    public boolean sendNewAccountPasswordChangeEmail(User user, String resetToken) {
        String setupUrl = frontendUrl + "/reset-password?token=" + resetToken;
        String loginUrl = frontendUrl + (user.getRole() == Role.ADMIN ? "/admin/login" : "/login");
        String subject = "Warehouse Inventory Account Created — Set Your Password";

        String html = """
                <div style="font-family:Segoe UI,Arial,sans-serif;max-width:600px;margin:0 auto;border:1px solid #e2e8f0;border-radius:10px;overflow:hidden;">
                  <div style="background:#1F3864;color:#ffffff;padding:20px 24px;">
                    <h2 style="margin:0;font-size:20px;">Warehouse Inventory &amp; Stock Movement System</h2>
                    <p style="margin:4px 0 0;font-size:13px;color:#cbd5e1;">Account Provisioning Notification</p>
                  </div>
                  <div style="padding:24px;color:#1e293b;line-height:1.6;">
                    <p>Hello <strong>%s</strong>,</p>
                    <p>An administrator has created your <strong>%s</strong> account in the Warehouse Inventory System.</p>
                    <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:12px 16px;margin:16px 0;">
                      <div><strong>Username:</strong> %s</div>
                      <div><strong>Email:</strong> %s</div>
                      <div><strong>Assigned Role:</strong> %s</div>
                    </div>
                    <p>Please click the button below to set or change your password before signing in (this link is valid for 24 hours):</p>
                    <p style="margin:22px 0;">
                      <a href="%s" style="background:#356AC3;color:#ffffff;text-decoration:none;padding:12px 22px;border-radius:6px;font-weight:600;display:inline-block;">
                        Set / Change Password
                      </a>
                    </p>
                    <p style="font-size:12.5px;color:#64748b;">Or copy this link into your browser:<br/>%s</p>
                    <p style="font-size:12.5px;color:#64748b;">Portal login URL: <a href="%s">%s</a></p>
                  </div>
                </div>
                """.formatted(
                escape(user.getFullName()),
                user.getRole().name(),
                escape(user.getUsername()),
                escape(user.getEmail()),
                user.getRole().name(),
                setupUrl,
                setupUrl,
                loginUrl,
                loginUrl
        );

        return sendHtmlMail(user.getEmail(), subject, html);
    }

    public boolean sendPasswordResetEmail(User user, String resetToken) {
        String resetUrl = frontendUrl + "/reset-password?token=" + resetToken;
        String subject = "Warehouse Inventory — Password Reset Request";

        String html = """
                <div style="font-family:Segoe UI,Arial,sans-serif;max-width:600px;margin:0 auto;border:1px solid #e2e8f0;border-radius:10px;overflow:hidden;">
                  <div style="background:#1F3864;color:#ffffff;padding:20px 24px;">
                    <h2 style="margin:0;font-size:20px;">Password Reset Request</h2>
                    <p style="margin:4px 0 0;font-size:13px;color:#cbd5e1;">Warehouse Inventory &amp; Stock Movement System</p>
                  </div>
                  <div style="padding:24px;color:#1e293b;line-height:1.6;">
                    <p>Hello <strong>%s</strong>,</p>
                    <p>We received a request to reset the password for your <strong>%s</strong> account (<code>%s</code>).</p>
                    <p>Click the button below to choose a new password (valid for 30 minutes):</p>
                    <p style="margin:22px 0;">
                      <a href="%s" style="background:#16A36A;color:#ffffff;text-decoration:none;padding:12px 22px;border-radius:6px;font-weight:600;display:inline-block;">
                        Reset Password
                      </a>
                    </p>
                    <p style="font-size:12.5px;color:#64748b;">Or copy this link into your browser:<br/>%s</p>
                    <p style="font-size:12.5px;color:#64748b;">If you did not request a password reset, you can safely ignore this email.</p>
                  </div>
                </div>
                """.formatted(
                escape(user.getFullName()),
                user.getRole().name(),
                escape(user.getUsername()),
                resetUrl,
                resetUrl
        );

        return sendHtmlMail(user.getEmail(), subject, html);
    }

    public boolean sendRegistrationWelcomeEmail(User user) {
        String loginUrl = frontendUrl + "/login";
        String subject = "Welcome to Warehouse Inventory — Storekeeper Account Registered";

        String html = """
                <div style="font-family:Segoe UI,Arial,sans-serif;max-width:600px;margin:0 auto;border:1px solid #e2e8f0;border-radius:10px;overflow:hidden;">
                  <div style="background:#1F3864;color:#ffffff;padding:20px 24px;">
                    <h2 style="margin:0;font-size:20px;">Welcome to Warehouse Inventory</h2>
                  </div>
                  <div style="padding:24px;color:#1e293b;line-height:1.6;">
                    <p>Hello <strong>%s</strong>,</p>
                    <p>Your <strong>STOREKEEPER</strong> account (<code>%s</code>) has been registered successfully.</p>
                    <p style="margin:22px 0;">
                      <a href="%s" style="background:#356AC3;color:#ffffff;text-decoration:none;padding:12px 22px;border-radius:6px;font-weight:600;display:inline-block;">
                        Sign In to Storekeeper Portal
                      </a>
                    </p>
                  </div>
                </div>
                """.formatted(escape(user.getFullName()), escape(user.getUsername()), loginUrl);

        return sendHtmlMail(user.getEmail(), subject, html);
    }

    private boolean sendHtmlMail(String to, String subject, String htmlContent) {
        if (mailSender == null || fromAddress == null || fromAddress.isBlank()) {
            log.warn("Mail sender not configured. Skipping email to {} ({})", to, subject);
            return false;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);
            mailSender.send(message);
            log.info("Email sent successfully to {} ({})", to, subject);
            return true;
        } catch (Exception ex) {
            log.error("Failed to send email to {}: {}", to, ex.getMessage());
            return false;
        }
    }

    private String escape(String raw) {
        if (raw == null) return "";
        return raw.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
