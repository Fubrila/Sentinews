package com.sentinews.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collection;
import java.util.stream.Collectors;

public class RequestAuditLoggingFilter extends OncePerRequestFilter {

    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT_LOGGER");
    private static final String ADMIN_LOGIN_PROCESS = "/admin/login/process";
    private static final String API_AUTH_PREFIX = "/api/auth/";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        long start = System.nanoTime();

        StatusCaptureResponseWrapper wrappedResponse = new StatusCaptureResponseWrapper(response);
        String method = request.getMethod();
        String path = buildPath(request);
        String ip = resolveClientIp(request);
        String userAgent = request.getHeader("User-Agent");

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String actor = resolveActor(auth);
        String roles = resolveRoles(auth);

        try {
            filterChain.doFilter(request, wrappedResponse);
        } finally {
            long durationMs = (System.nanoTime() - start) / 1_000_000L;
            int status = wrappedResponse.getStatus();
            if (shouldLog(path)) {
                auditLogger.info(
                        "actor={} roles={} ip={} method={} path=\"{}\" status={} durationMs={} ua=\"{}\"",
                        sanitize(actor),
                        sanitize(roles),
                        sanitize(ip),
                        sanitize(method),
                        sanitize(path),
                        status,
                        durationMs,
                        sanitize(userAgent)
                );
            }
        }
    }

    private boolean shouldLog(String path) {
        if (!StringUtils.hasText(path)) {
            return false;
        }
        return path.startsWith(API_AUTH_PREFIX) || path.startsWith(ADMIN_LOGIN_PROCESS);
    }

    private String buildPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String query = request.getQueryString();
        if (!StringUtils.hasText(query)) {
            return uri;
        }
        return uri + "?" + query;
    }

    private String resolveActor(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null || "anonymousUser".equals(auth.getName())) {
            return "ANONYMOUS";
        }
        return auth.getName();
    }

    private String resolveRoles(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) {
            return "-";
        }
        Collection<? extends GrantedAuthority> authorities = auth.getAuthorities();
        if (authorities == null || authorities.isEmpty()) {
            return "-";
        }
        String roles = authorities.stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.joining(","));
        return StringUtils.hasText(roles) ? roles : "-";
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwardedFor)) {
            int comma = forwardedFor.indexOf(',');
            return (comma > 0 ? forwardedFor.substring(0, comma) : forwardedFor).trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (StringUtils.hasText(realIp)) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }

    private String sanitize(String value) {
        if (!StringUtils.hasText(value)) {
            return "-";
        }
        String cleaned = value.replace('\n', ' ')
                .replace('\r', ' ')
                .replace('\t', ' ')
                .trim();
        return StringUtils.hasText(cleaned) ? cleaned : "-";
    }

    private static class StatusCaptureResponseWrapper extends HttpServletResponseWrapper {
        private int status = HttpServletResponse.SC_OK;

        private StatusCaptureResponseWrapper(HttpServletResponse response) {
            super(response);
        }

        @Override
        public void setStatus(int sc) {
            this.status = sc;
            super.setStatus(sc);
        }

        @Override
        public void sendError(int sc) throws IOException {
            this.status = sc;
            super.sendError(sc);
        }

        @Override
        public void sendError(int sc, String msg) throws IOException {
            this.status = sc;
            super.sendError(sc, msg);
        }

        @Override
        public void sendRedirect(String location) throws IOException {
            this.status = HttpServletResponse.SC_FOUND;
            super.sendRedirect(location);
        }

        @Override
        public int getStatus() {
            return status;
        }
    }
}
