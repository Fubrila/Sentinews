package com.sentinews.security;

import com.sentinews.service.AdminAuditService;
import com.sentinews.service.AdminLoginAttemptService;
import com.sentinews.service.LoginAttemptService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class AdminLoginFailureHandler implements AuthenticationFailureHandler {

    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT_LOGGER");
    private static final long MAX_DURATION_MS = 30 * 60 * 1000L;

    private final AdminLoginAttemptService adminLoginAttemptService;
    private final AdminAuditService adminAuditService;
    private final LoginAttemptService loginAttemptService;

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException, ServletException {
        String email = request.getParameter("email");
        String ip = request.getRemoteAddr();
        if (email != null && !email.isBlank()) {
            adminLoginAttemptService.recordFailedAttempt(email, ip);
        }

        adminAuditService.logAction(email, "ADMIN_LOGIN_FAILURE", "AUTH", null, exception.getMessage(), ip);

        loginAttemptService.recordAttempt(
                email,
                null,
                false,
                parseLoginStartMs(request.getParameter("loginStartMs")),
                ip,
                request.getHeader("User-Agent"),
                "ADMIN_PORTAL"
        );

        auditLogger.info(
                "login actor={} role=UNKNOWN source=ADMIN_PORTAL success=false durationMs={} ip={} ua=\"{}\"",
                safe(email),
                resolveDurationMs(parseLoginStartMs(request.getParameter("loginStartMs"))),
                safe(ip),
                safe(request.getHeader("User-Agent"))
        );

        response.sendRedirect("/admin/login?error=true");
    }

    private Long parseLoginStartMs(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Long resolveDurationMs(Long loginStartMs) {
        if (loginStartMs == null) {
            return null;
        }
        long duration = System.currentTimeMillis() - loginStartMs;
        if (duration < 0 || duration > MAX_DURATION_MS) {
            return null;
        }
        return duration;
    }

    private String safe(String value) {
        if (value == null || value.isBlank()) {
            return "-";
        }
        return value.replace('\n', ' ')
                .replace('\r', ' ')
                .replace('\t', ' ')
                .trim();
    }
}
