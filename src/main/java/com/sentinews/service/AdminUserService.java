package com.sentinews.service;

import com.sentinews.dto.AdminAuditLogDto;
import com.sentinews.dto.AdminStatsResponse;
import com.sentinews.dto.CreateAdminRequest;
import com.sentinews.dto.UserProfile;
import com.sentinews.entity.User;
import com.sentinews.repository.UserRepository;
import com.sentinews.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminUserService {

    private static final String ROLE_ADMIN = "ADMIN";
    private static final String ROLE_SUPER_ADMIN = "SUPER_ADMIN";

    private final UserRepository userRepository;
    private final com.sentinews.repository.ArticleRepository articleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;
    private final AdminAuditService adminAuditService;
    private final LoginAttemptService loginAttemptService;
    @Value("${app.base-url:http://localhost:8082}")
    private String baseUrl;

    @Transactional
    public UserProfile createAdmin(CreateAdminRequest request, String creatorEmail, String creatorIp) {
        String email = request.getEmail().toLowerCase(Locale.ROOT).trim();
        if (userRepository.findByEmail(email).isPresent()) {
            throw new RuntimeException("Email is already registered");
        }

        String role = normalizeAdminRole(request.getRole());
        String tempPassword = generateTemporaryPassword();

        User creator = userRepository.findByEmail(creatorEmail)
                .orElseThrow(() -> new RuntimeException("Creator account not found"));

        User admin = User.builder()
                .email(email)
                .password(passwordEncoder.encode(tempPassword))
                .firstName(request.getFirstName().trim())
                .lastName(request.getLastName().trim())
                .role(role)
                .createdBy(creator.getId())
                .verified(true)
                .enabled(true)
                .preferences(Map.of("topics", new String[]{"technology"}, "preferredGenre", "technology"))
                .resetToken(jwtUtil.generateResetToken(email))
                .build();

        admin = userRepository.save(admin);

        String html = emailTemplateService.adminInvitationTemplate(
                admin.getFirstName(),
                baseUrl + "/admin/login",
                tempPassword,
                baseUrl + "/reset-password?token=" + admin.getResetToken()
        );

        try {
            emailService.sendHtmlEmail(admin.getEmail(), "Sentinews Admin Access Invitation", html);
        } catch (RuntimeException ignored) {
            // Keep creation flow available in local/dev even if SMTP is unavailable.
        }

        notifyExistingAdmins(admin, creatorEmail);

        adminAuditService.logAction(
                creatorEmail,
                "ADMIN_CREATED",
                "USER",
                admin.getId(),
                "Created admin " + admin.getEmail() + " with role " + role,
                creatorIp
        );

        return UserProfile.fromEntity(admin);
    }

    public List<UserProfile> allUsers() {
        return userRepository.findAll().stream()
                .map(UserProfile::fromEntity)
                .collect(Collectors.toList());
    }

    @Transactional
    public UserProfile updateRole(Long id, String role, String actorEmail, String actorIp) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));

        String normalized = normalizeRole(role);
        user.setRole(normalized);
        userRepository.save(user);

        adminAuditService.logAction(
                actorEmail,
                "USER_ROLE_UPDATED",
                "USER",
                user.getId(),
                "Changed role to " + normalized,
                actorIp
        );

        return UserProfile.fromEntity(user);
    }

    @Transactional
    public void disableUser(Long id, String actorEmail, String actorIp) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));

        user.setEnabled(false);
        userRepository.save(user);

        adminAuditService.logAction(
                actorEmail,
                "USER_DISABLED",
                "USER",
                user.getId(),
                "Disabled user account",
                actorIp
        );
    }

    @Transactional
    public void deleteUser(Long id, String actorEmail, String actorIp) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));

        userRepository.delete(user);

        adminAuditService.logAction(
                actorEmail,
                "USER_DELETED",
                "USER",
                id,
                "Deleted user " + user.getEmail(),
                actorIp
        );
    }

    public AdminStatsResponse stats() {
        long totalUsers = userRepository.count();
        long totalArticles = articleRepository.count();
        long activeNewsSources = articleRepository.countDistinctSources();
        long pendingIssues = adminAuditService.recentActivity().stream()
                .filter(log -> "ADMIN_LOGIN_FAILED".equals(log.getAction()))
                .count();

        java.time.Instant windowStart = loginAttemptService.windowStart();
        long loginAttempts = loginAttemptService.countAttemptsSince(windowStart);
        Double avgLoginTimeMs = loginAttemptService.averageDurationMsSince(windowStart);
        long loginWindowHours = loginAttemptService.getWindowHours();

        List<UserProfile> recentUsers = userRepository.findAll().stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .limit(5)
                .map(UserProfile::fromEntity)
                .toList();

        List<AdminAuditLogDto> recentActivity = adminAuditService.recentActivity().stream()
                .limit(10)
                .map(AdminAuditLogDto::fromEntity)
                .toList();

        return AdminStatsResponse.builder()
                .totalUsers(totalUsers)
                .totalArticles(totalArticles)
                .activeNewsSources(activeNewsSources)
                .pendingIssues(pendingIssues)
                .loginAttempts(loginAttempts)
                .avgLoginTimeMs(avgLoginTimeMs)
                .loginWindowHours(loginWindowHours)
                .recentRegistrations(recentUsers)
                .recentActivity(recentActivity)
                .build();
    }

    private void notifyExistingAdmins(User newAdmin, String creatorEmail) {
        List<User> admins = userRepository.findAllByRoleIn(List.of(ROLE_ADMIN, ROLE_SUPER_ADMIN));
        String subject = "New Sentinews Admin Created";
        for (User admin : admins) {
            if (admin.getEmail().equalsIgnoreCase(newAdmin.getEmail())) {
                continue;
            }
            try {
                String body = "<p>Hello " + admin.getFirstName() + ",</p>"
                        + "<p>A new admin account has been created:</p>"
                        + "<ul><li>Email: " + newAdmin.getEmail() + "</li><li>Role: " + newAdmin.getRole() + "</li><li>Created by: " + creatorEmail + "</li></ul>";
                emailService.sendHtmlEmail(admin.getEmail(), subject, body);
            } catch (RuntimeException ignored) {
                // Keep flow non-blocking for local setup.
            }
        }
    }

    private String normalizeAdminRole(String role) {
        String normalized = normalizeRole(role);
        if (!ROLE_ADMIN.equals(normalized) && !ROLE_SUPER_ADMIN.equals(normalized)) {
            throw new RuntimeException("Role must be ADMIN or SUPER_ADMIN");
        }
        return normalized;
    }

    private String normalizeRole(String role) {
        String normalized = role == null ? "USER" : role.trim().toUpperCase(Locale.ROOT);
        if (!List.of("USER", ROLE_ADMIN, ROLE_SUPER_ADMIN).contains(normalized)) {
            throw new RuntimeException("Unsupported role: " + role);
        }
        return normalized;
    }

    private String generateTemporaryPassword() {
        final String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789!@#$%";
        SecureRandom random = new SecureRandom();
        StringBuilder builder = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            builder.append(chars.charAt(random.nextInt(chars.length())));
        }
        return builder.toString();
    }
}
