package com.sentinews.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class AdminStatsResponse {
    private long totalUsers;
    private long totalArticles;
    private long activeNewsSources;
    private long pendingIssues;
    private long loginAttempts;
    private Double avgLoginTimeMs;
    private long loginWindowHours;
    private List<UserProfile> recentRegistrations;
    private List<AdminAuditLogDto> recentActivity;
}
