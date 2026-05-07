package com.sentinews.service;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
public class EmailTemplateService {

    private final ResourceLoader resourceLoader;

    public String verificationTemplate(String firstName, String verificationUrl) {
        String template = readTemplate("classpath:templates/emails/verification.html");
        return template
                .replace("{{firstName}}", firstName)
                .replace("{{verificationUrl}}", verificationUrl);
    }

    public String resetPasswordTemplate(String firstName, String resetUrl) {
        String template = readTemplate("classpath:templates/emails/reset-password.html");
        return template
                .replace("{{firstName}}", firstName)
                .replace("{{resetUrl}}", resetUrl);
    }

    public String adminInvitationTemplate(String firstName, String adminLoginUrl, String tempPassword, String resetUrl) {
        String template = readTemplate("classpath:templates/emails/admin-invitation.html");
        return template
                .replace("{{firstName}}", firstName)
                .replace("{{adminLoginUrl}}", adminLoginUrl)
                .replace("{{tempPassword}}", tempPassword)
                .replace("{{resetUrl}}", resetUrl);
    }

    private String readTemplate(String location) {
        Resource resource = resourceLoader.getResource(location);
        try (var inputStream = resource.getInputStream()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new RuntimeException("Unable to read email template: " + location, ex);
        }
    }
}
