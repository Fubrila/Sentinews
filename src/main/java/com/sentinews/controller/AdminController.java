package com.sentinews.controller;

import com.sentinews.dto.AdminStatsResponse;
import com.sentinews.dto.AdminReadingAnalyticsDto;
import com.sentinews.dto.ArticleDTO;
import com.sentinews.dto.AuditLogResponse;
import com.sentinews.dto.CreateAdminRequest;
import com.sentinews.dto.ImportArticleRequest;
import com.sentinews.dto.LoginAttemptDto;
import com.sentinews.dto.MessageResponse;
import com.sentinews.dto.NewsSourceStatusDto;
import com.sentinews.dto.NewsSyncResponse;
import com.sentinews.dto.UpdateUserRoleRequest;
import com.sentinews.dto.UserProfile;
import com.sentinews.service.AdminArticleService;
import com.sentinews.service.AdminReadingAnalyticsService;
import com.sentinews.service.AuditLogService;
import com.sentinews.service.AdminUserService;
import com.sentinews.service.LoginAttemptService;
import com.sentinews.service.ScheduledNewsImportService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
public class AdminController {

    private final AdminUserService adminUserService;
    private final AdminArticleService adminArticleService;
    private final AdminReadingAnalyticsService adminReadingAnalyticsService;
    private final AuditLogService auditLogService;
    private final LoginAttemptService loginAttemptService;
    private final ScheduledNewsImportService scheduledNewsImportService;

    @PostMapping("/users/create-admin")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<UserProfile> createAdmin(
            @Valid @RequestBody CreateAdminRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest
    ) {
        UserProfile profile = adminUserService.createAdmin(request, authentication.getName(), servletRequest.getRemoteAddr());
        return ResponseEntity.ok(profile);
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserProfile>> users() {
        return ResponseEntity.ok(adminUserService.allUsers());
    }

    @PutMapping("/users/{id}/role")
    public ResponseEntity<UserProfile> updateRole(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRoleRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(adminUserService.updateRole(id, request.getRole(), authentication.getName(), servletRequest.getRemoteAddr()));
    }

    @PutMapping("/users/{id}/disable")
    public ResponseEntity<MessageResponse> disableUser(
            @PathVariable Long id,
            Authentication authentication,
            HttpServletRequest servletRequest
    ) {
        adminUserService.disableUser(id, authentication.getName(), servletRequest.getRemoteAddr());
        return ResponseEntity.ok(new MessageResponse("User disabled"));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<MessageResponse> deleteUser(
            @PathVariable Long id,
            Authentication authentication,
            HttpServletRequest servletRequest
    ) {
        adminUserService.deleteUser(id, authentication.getName(), servletRequest.getRemoteAddr());
        return ResponseEntity.ok(new MessageResponse("User deleted"));
    }

    @GetMapping("/stats")
    public ResponseEntity<AdminStatsResponse> stats() {
        return ResponseEntity.ok(adminUserService.stats());
    }

    @PostMapping("/articles/import")
    public ResponseEntity<ArticleDTO> importArticle(
            @Valid @RequestBody ImportArticleRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(
                adminArticleService.importFromUrl(request, authentication.getName(), servletRequest.getRemoteAddr())
        );
    }

    @GetMapping("/articles")
    public ResponseEntity<List<ArticleDTO>> articles(
            @RequestParam(defaultValue = "10") int limit
    ) {
        return ResponseEntity.ok(adminArticleService.recentArticles(limit));
    }

    @GetMapping("/reading-analytics")
    public ResponseEntity<List<AdminReadingAnalyticsDto>> readingAnalytics(
            @RequestParam(defaultValue = "20") int limit
    ) {
        return ResponseEntity.ok(adminReadingAnalyticsService.recent(limit));
    }

    @GetMapping("/news-sources")
    public ResponseEntity<List<NewsSourceStatusDto>> newsSources() {
        return ResponseEntity.ok(scheduledNewsImportService.getSourceStatuses());
    }

    @PostMapping("/news-sources/sync")
    public ResponseEntity<NewsSyncResponse> syncNewsSources(
            Authentication authentication,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(
                scheduledNewsImportService.syncAllSources(authentication.getName(), servletRequest.getRemoteAddr())
        );
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<AuditLogResponse> auditLogs(
            @RequestParam(defaultValue = "200") int limit
    ) {
        return ResponseEntity.ok(auditLogService.readAuditLog(limit));
    }

    @GetMapping("/login-attempts")
    public ResponseEntity<List<LoginAttemptDto>> loginAttempts(
            @RequestParam(defaultValue = "50") int limit
    ) {
        return ResponseEntity.ok(
                loginAttemptService.recentAttempts(limit).stream()
                        .map(LoginAttemptDto::fromEntity)
                        .toList()
        );
    }
}
