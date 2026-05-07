package com.sentinews.dto;

import com.sentinews.entity.LoginAttempt;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class LoginAttemptDto {
    private Long id;
    private String email;
    private String role;
    private boolean success;
    private Long durationMs;
    private String source;
    private String ipAddress;
    private Instant createdAt;

    public static LoginAttemptDto fromEntity(LoginAttempt attempt) {
        return LoginAttemptDto.builder()
                .id(attempt.getId())
                .email(attempt.getEmail())
                .role(attempt.getRole())
                .success(attempt.isSuccess())
                .durationMs(attempt.getDurationMs())
                .source(attempt.getSource())
                .ipAddress(attempt.getIpAddress())
                .createdAt(attempt.getCreatedAt())
                .build();
    }
}
