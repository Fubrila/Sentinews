package com.sentinews.service;

import com.sentinews.dto.AuthResponse;
import com.sentinews.dto.GoogleAuthRequest;
import com.sentinews.dto.LoginRequest;
import com.sentinews.dto.RegisterRequest;
import com.sentinews.dto.ResetPasswordRequest;
import com.sentinews.dto.UserProfile;
import com.sentinews.entity.User;
import com.sentinews.repository.UserRepository;
import com.sentinews.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuthService {

    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT_LOGGER");
    private static final long MAX_DURATION_MS = 30 * 60 * 1000L;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final UserDetailsService userDetailsService;
    private final JwtUtil jwtUtil;
    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;
    private final GoogleTokenVerifierService googleTokenVerifierService;
    private final JwtBlacklistService jwtBlacklistService;
    private final CaptchaVerificationService captchaVerificationService;
    private final LoginAttemptService loginAttemptService;

    @Value("${app.base-url}")
    private String appBaseUrl;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.getEmail().toLowerCase().trim();
        if (userRepository.findByEmail(email).isPresent()) {
            throw new RuntimeException("Email is already registered");
        }

        boolean emailVerificationEnabled = isEmailDeliveryConfigured();
        String verificationToken = emailVerificationEnabled ? UUID.randomUUID().toString() : null;

        User user = User.builder()
                .email(email)
                .password(passwordEncoder.encode(request.getPassword()))
                .firstName(request.getFirstName().trim())
                .lastName(request.getLastName().trim())
                .age(request.getAge())
                .role("USER")
                .verified(!emailVerificationEnabled)
                .verificationToken(verificationToken)
                .preferences(buildPreferences(request.getNewsGenre()))
                .build();
        userRepository.save(user);

        String message = "Registration successful. Please verify your email.";
        if (emailVerificationEnabled) {
            try {
                String verifyUrl = appBaseUrl + "/api/auth/verify/" + user.getVerificationToken();
                String html = emailTemplateService.verificationTemplate(user.getFirstName(), verifyUrl);
                emailService.sendHtmlEmail(user.getEmail(), "Verify your Sentinews account", html);
            } catch (RuntimeException ex) {
                // Keep local/dev onboarding unblocked if SMTP auth is misconfigured.
                log.warn("Email delivery failed for {}. Enabling account for local usage.", user.getEmail(), ex);
                user.setVerified(true);
                user.setVerificationToken(null);
                userRepository.save(user);
                message = "Registration successful. Email verification is unavailable, account has been activated.";
            }
        } else {
            message = "Registration successful. Email verification is disabled in local setup.";
        }

        return AuthResponse.builder()
                .message(message)
                .tokenType("Bearer")
                .expiresIn(jwtUtil.getJwtExpirationMs() / 1000)
                .redirectPath(resolveRedirectPath(user.getRole()))
                .user(UserProfile.fromEntity(user))
                .build();
    }

    public AuthResponse login(LoginRequest request, String remoteIp, String userAgent) {
        String email = request.getEmail().toLowerCase().trim();
        boolean success = false;
        String role = null;

        try {
            captchaVerificationService.verifyToken(request.getCaptchaToken(), remoteIp);

            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.getPassword())
            );

            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("User not found"));

            if (Boolean.FALSE.equals(user.getVerified())) {
                throw new RuntimeException("Email not verified");
            }

            UserDetails userDetails = userDetailsService.loadUserByUsername(email);
            String jwt = jwtUtil.generateToken(userDetails);
            AuthResponse response = AuthResponse.builder()
                    .token(jwt)
                    .tokenType("Bearer")
                    .expiresIn(jwtUtil.getJwtExpirationMs() / 1000)
                    .message("Login successful")
                    .redirectPath(resolveRedirectPath(user.getRole()))
                    .user(UserProfile.fromEntity(user))
                    .build();

            success = true;
            role = user.getRole();
            return response;
        } catch (RuntimeException ex) {
            throw ex;
        } finally {
            try {
                loginAttemptService.recordAttempt(
                        email,
                        role,
                        success,
                        request.getLoginStartMs(),
                        remoteIp,
                        userAgent,
                        "USER_PORTAL"
                );
            } catch (RuntimeException ignored) {
                log.warn("Failed to record login attempt for {}", email);
            }

            auditLogger.info(
                    "login actor={} role={} source=USER_PORTAL success={} durationMs={} ip={} ua=\"{}\"",
                    safe(email),
                    safe(role),
                    success,
                    resolveDurationMs(request.getLoginStartMs()),
                    safe(remoteIp),
                    safe(userAgent)
            );
        }
    }

    @Transactional
    public AuthResponse googleAuth(GoogleAuthRequest request) {
        GoogleTokenVerifierService.GoogleUser googleUser = googleTokenVerifierService.verify(request.getIdToken());

        User user = userRepository.findByEmail(googleUser.getEmail().toLowerCase().trim())
                .orElseGet(() -> userRepository.save(User.builder()
                        .email(googleUser.getEmail().toLowerCase().trim())
                        .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                        .firstName(googleUser.getFirstName())
                        .lastName(googleUser.getLastName())
                        .role("USER")
                        .verified(true)
                        .preferences(buildPreferences("world"))
                        .build()));

        if (!Boolean.TRUE.equals(user.getVerified())) {
            user.setVerified(true);
            user.setVerificationToken(null);
            userRepository.save(user);
        }

        String jwt = jwtUtil.generateToken(user.getEmail());
        return AuthResponse.builder()
                .token(jwt)
                .tokenType("Bearer")
                .expiresIn(jwtUtil.getJwtExpirationMs() / 1000)
                .message("Google login successful")
                .redirectPath(resolveRedirectPath(user.getRole()))
                .user(UserProfile.fromEntity(user))
                .build();
    }

    @Transactional
    public void verifyEmail(String token) {
        User user = userRepository.findByVerificationToken(token)
                .orElseThrow(() -> new RuntimeException("Invalid verification token"));

        if (Boolean.TRUE.equals(user.getVerified())) {
            return;
        }
        user.setVerified(true);
        user.setVerificationToken(null);
        userRepository.save(user);
    }

    @Transactional
    public void forgotPassword(String email) {
        if (!StringUtils.hasText(email)) {
            return;
        }
        userRepository.findByEmail(email.toLowerCase().trim()).ifPresent(user -> {
            String resetToken = jwtUtil.generateResetToken(user.getEmail());
            user.setResetToken(resetToken);
            userRepository.save(user);

            String resetUrl = appBaseUrl + "/reset-password?token=" + resetToken;
            String html = emailTemplateService.resetPasswordTemplate(user.getFirstName(), resetUrl);
            emailService.sendHtmlEmail(user.getEmail(), "Reset your Sentinews password", html);
        });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        User user = userRepository.findByResetToken(request.getToken())
                .orElseThrow(() -> new RuntimeException("Invalid reset token"));

        if (!jwtUtil.validateResetToken(request.getToken(), user.getEmail())) {
            throw new RuntimeException("Expired or invalid reset token");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setResetToken(null);
        userRepository.save(user);
    }

    public void logout(String token) {
        if (StringUtils.hasText(token) && jwtUtil.validateToken(token)) {
            Instant expiry = jwtUtil.extractExpiration(token).toInstant();
            jwtBlacklistService.blacklist(token, expiry);
        }
    }

    private Map<String, Object> buildPreferences(String newsGenre) {
        String normalizedGenre = StringUtils.hasText(newsGenre) ? newsGenre.trim().toLowerCase() : "world";

        Map<String, Object> preferences = new HashMap<>();
        preferences.put("topics", new String[]{normalizedGenre});
        preferences.put("preferredGenre", normalizedGenre);
        preferences.put("sentimentPreference", "all");
        return preferences;
    }

    private boolean isEmailDeliveryConfigured() {
        return StringUtils.hasText(mailUsername)
                && StringUtils.hasText(mailPassword)
                && !"your-email@gmail.com".equalsIgnoreCase(mailUsername.trim())
                && !"your-app-password".equals(mailPassword.trim());
    }

    private String resolveRedirectPath(String role) {
        return ("ADMIN".equalsIgnoreCase(role) || "SUPER_ADMIN".equalsIgnoreCase(role))
                ? "/admin/dashboard"
                : "/dashboard";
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
        if (!StringUtils.hasText(value)) {
            return "-";
        }
        return value.replace('\n', ' ')
                .replace('\r', ' ')
                .replace('\t', ' ')
                .trim();
    }
}
