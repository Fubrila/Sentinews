package com.sentinews.service;

import com.sentinews.entity.AdminAuditLog;
import com.sentinews.repository.AdminAuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminAuditService {

    private final AdminAuditLogRepository adminAuditLogRepository;

    @Transactional
    public void logAction(String adminEmail, String action, String targetType, Long targetId, String details, String ipAddress) {
        AdminAuditLog log = AdminAuditLog.builder()
                .adminEmail(adminEmail == null ? "SYSTEM" : adminEmail)
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .details(details)
                .ipAddress(ipAddress)
                .build();
        adminAuditLogRepository.save(log);
    }

    public List<AdminAuditLog> recentActivity() {
        return adminAuditLogRepository.findTop50ByOrderByCreatedAtDesc();
    }
}
