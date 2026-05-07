package com.sentinews.config;

import com.sentinews.entity.User;
import com.sentinews.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashMap;
import java.util.Locale;

@Slf4j
@Configuration
@Profile("dev")
@RequiredArgsConstructor
public class DevAdminBootstrapConfig {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.bootstrap.enabled:true}")
    private boolean bootstrapEnabled;

    @Value("${app.admin.bootstrap.email:admin@sentinews.local}")
    private String bootstrapEmail;

    @Value("${app.admin.bootstrap.password:Admin@12345}")
    private String bootstrapPassword;

    @Value("${app.admin.bootstrap.first-name:System}")
    private String bootstrapFirstName;

    @Value("${app.admin.bootstrap.last-name:Admin}")
    private String bootstrapLastName;

    @Value("${app.admin.bootstrap.reset-password:true}")
    private boolean resetPassword;

    @Bean
    public CommandLineRunner ensureDevSuperAdmin() {
        return args -> {
            if (!bootstrapEnabled) {
                return;
            }

            String email = bootstrapEmail.toLowerCase(Locale.ROOT).trim();
            User user = userRepository.findByEmail(email).orElse(null);

            if (user == null) {
                User admin = User.builder()
                        .email(email)
                        .password(passwordEncoder.encode(bootstrapPassword))
                        .firstName(bootstrapFirstName)
                        .lastName(bootstrapLastName)
                        .role("SUPER_ADMIN")
                        .enabled(true)
                        .verified(true)
                        .preferences(new HashMap<>())
                        .build();
                userRepository.save(admin);
                log.warn("Dev SUPER_ADMIN created: {} / {}", email, bootstrapPassword);
                return;
            }

            user.setRole("SUPER_ADMIN");
            user.setEnabled(true);
            user.setVerified(true);
            if (resetPassword) {
                user.setPassword(passwordEncoder.encode(bootstrapPassword));
            }
            userRepository.save(user);
            log.warn("Dev SUPER_ADMIN updated: {} / {}", email, bootstrapPassword);
        };
    }
}
