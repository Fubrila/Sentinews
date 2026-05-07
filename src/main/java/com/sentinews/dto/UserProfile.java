package com.sentinews.dto;

import com.sentinews.entity.User;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
public class UserProfile {
    private Long id;
    private String email;
    private String firstName;
    private String lastName;
    private Integer age;
    private String role;
    private Long createdBy;
    private boolean enabled;
    private boolean verified;
    private Instant createdAt;
    private Instant updatedAt;
    private Map<String, Object> preferences;

    public static UserProfile fromEntity(User user) {
        return UserProfile.builder()
                .id(user.getId())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .age(user.getAge())
                .role(user.getRole())
                .createdBy(user.getCreatedBy())
                .enabled(!Boolean.FALSE.equals(user.getEnabled()))
                .verified(!Boolean.FALSE.equals(user.getVerified()))
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .preferences(user.getPreferences())
                .build();
    }
}
