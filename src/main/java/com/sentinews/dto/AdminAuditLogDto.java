package com.sentinews.dto;

import com.sentinews.entity.AdminAuditLog;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class AdminAuditLogDto {
    private Long id;
    private String adminEmail;
    private String action;
    private String targetType;
    private Long targetId;
    private String details;
    private String ipAddress;
    private Instant createdAt;

    public static AdminAuditLogDto fromEntity(AdminAuditLog log) {
        return AdminAuditLogDto.builder()
                .id(log.getId())
                .adminEmail(log.getAdminEmail())
                .action(log.getAction())
                .targetType(log.getTargetType())
                .targetId(log.getTargetId())
                .details(log.getDetails())
                .ipAddress(log.getIpAddress())
                .createdAt(log.getCreatedAt())
                .build();
    }
}
