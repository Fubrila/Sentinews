package com.sentinews.service;

import com.sentinews.entity.User;
import com.sentinews.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class AdminLoginAttemptService {

    private static final int MAX_ATTEMPTS = 5;

    private final UserRepository userRepository;
    private final AdminAuditService adminAuditService;

    @Transactional
    public void recordFailedAttempt(String email, String ipAddress) {
        userRepository.findByEmail(email.toLowerCase().trim()).ifPresent(user -> {
            int current = user.getFailedAdminLoginAttempts() == null ? 0 : user.getFailedAdminLoginAttempts();
            int nextCount = current + 1;
            user.setFailedAdminLoginAttempts(nextCount);
            if (nextCount >= MAX_ATTEMPTS) {
                user.setAdminLockedUntil(Instant.now().plus(30, ChronoUnit.MINUTES));
            }
            userRepository.save(user);

            adminAuditService.logAction(
                    user.getEmail(),
                    "ADMIN_LOGIN_FAILED",
                    "USER",
                    user.getId(),
                    "Failed admin login attempt " + nextCount,
                    ipAddress
            );
        });
    }

    @Transactional
    public void clearFailedAttempts(String email) {
        userRepository.findByEmail(email.toLowerCase().trim()).ifPresent(user -> {
            int current = user.getFailedAdminLoginAttempts() == null ? 0 : user.getFailedAdminLoginAttempts();
            if (current != 0 || user.getAdminLockedUntil() != null) {
                user.setFailedAdminLoginAttempts(0);
                user.setAdminLockedUntil(null);
                userRepository.save(user);
            }
        });
    }

    public boolean isLocked(User user) {
        Instant lockedUntil = user.getAdminLockedUntil();
        return lockedUntil != null && lockedUntil.isAfter(Instant.now());
    }
}
