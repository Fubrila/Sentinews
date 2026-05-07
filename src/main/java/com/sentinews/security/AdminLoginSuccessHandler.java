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
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class AdminLoginSuccessHandler implements AuthenticationSuccessHandler {

    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT_LOGGER");
    private static final long MAX_DURATION_MS = 30 * 60 * 1000L;

    private final AdminLoginAttemptService adminLoginAttemptService;
    private final AdminAuditService adminAuditService;
    private final LoginAttemptService loginAttemptService;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException {
        String email = authentication.getName();
        String ip = request.getRemoteAddr();

        String role = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.replace("ROLE_", ""))
                .findFirst()
                .orElse("UNKNOWN");

        adminLoginAttemptService.clearFailedAttempts(email);
        adminAuditService.logAction(email, "ADMIN_LOGIN_SUCCESS", "AUTH", null, "Admin portal login success", ip);

        loginAttemptService.recordAttempt(
                email,
                role,
                true,
                parseLoginStartMs(request.getParameter("loginStartMs")),
                ip,
                request.getHeader("User-Agent"),
                "ADMIN_PORTAL"
        );

        auditLogger.info(
                "login actor={} role={} source=ADMIN_PORTAL success=true durationMs={} ip={} ua=\"{}\"",
                safe(email),
                safe(role),
                resolveDurationMs(parseLoginStartMs(request.getParameter("loginStartMs"))),
                safe(ip),
                safe(request.getHeader("User-Agent"))
        );

        boolean admin = "ADMIN".equalsIgnoreCase(role) || "SUPER_ADMIN".equalsIgnoreCase(role);
        if (admin) {
            response.sendRedirect("/admin/dashboard");
        } else {
            response.sendRedirect("/dashboard");
        }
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
