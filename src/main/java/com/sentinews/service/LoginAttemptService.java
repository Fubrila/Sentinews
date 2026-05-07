package com.sentinews.service;

import com.sentinews.entity.LoginAttempt;
import com.sentinews.entity.User;
import com.sentinews.repository.LoginAttemptRepository;
import com.sentinews.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class LoginAttemptService {

    private static final long MAX_DURATION_MS = 30 * 60 * 1000L;

    private final LoginAttemptRepository loginAttemptRepository;
    private final UserRepository userRepository;

    @Value("${app.login-metrics.window-hours:24}")
    private long windowHours;

    public void recordAttempt(String email,
                              String role,
                              boolean success,
                              Long loginStartMs,
                              String ipAddress,
                              String userAgent,
                              String source) {
        String normalizedEmail = normalizeEmail(email);
        String resolvedRole = resolveRole(normalizedEmail, role);
        Long durationMs = resolveDurationMs(loginStartMs);

        LoginAttempt attempt = LoginAttempt.builder()
                .email(normalizedEmail)
                .role(resolvedRole)
                .success(success)
                .durationMs(durationMs)
                .source(source)
                .ipAddress(trimToNull(ipAddress))
                .userAgent(trimToNull(userAgent))
                .build();
        loginAttemptRepository.save(attempt);
    }

    public long countAttemptsSince(Instant since) {
        return loginAttemptRepository.countByCreatedAtAfter(since);
    }

    public Double averageDurationMsSince(Instant since) {
        return loginAttemptRepository.averageDurationMsSince(since);
    }

    public long getWindowHours() {
        return windowHours;
    }

    public Instant windowStart() {
        return Instant.now().minus(windowHours, ChronoUnit.HOURS);
    }

    public List<LoginAttempt> recentAttempts(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 200);
        return loginAttemptRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(0, safeLimit));
    }

    private Long resolveDurationMs(Long loginStartMs) {
        if (loginStartMs == null) {
            return null;
        }
        long now = System.currentTimeMillis();
        long duration = now - loginStartMs;
        if (duration < 0 || duration > MAX_DURATION_MS) {
            return null;
        }
        return duration;
    }

    private String resolveRole(String normalizedEmail, String role) {
        if (StringUtils.hasText(role)) {
            return role.trim().toUpperCase(Locale.ROOT);
        }
        if (!StringUtils.hasText(normalizedEmail)) {
            return "UNKNOWN";
        }
        Optional<User> user = userRepository.findByEmail(normalizedEmail);
        return user.map(User::getRole).orElse("UNKNOWN");
    }

    private String normalizeEmail(String email) {
        if (!StringUtils.hasText(email)) {
            return null;
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
