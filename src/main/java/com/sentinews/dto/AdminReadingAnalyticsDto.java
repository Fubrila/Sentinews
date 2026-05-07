package com.sentinews.dto;

import com.sentinews.entity.ArticleReadingProgress;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class AdminReadingAnalyticsDto {
    private Long articleId;
    private String articleTitle;
    private String articleTopic;
    private Long userId;
    private String userEmail;
    private String userName;
    private long totalReadingSeconds;
    private long sessionCount;
    private Instant lastReadAt;

    public static AdminReadingAnalyticsDto fromEntity(ArticleReadingProgress progress) {
        return AdminReadingAnalyticsDto.builder()
                .articleId(progress.getArticle().getId())
                .articleTitle(progress.getArticle().getTitle())
                .articleTopic(progress.getArticle().getTopic())
                .userId(progress.getUser().getId())
                .userEmail(progress.getUser().getEmail())
                .userName(progress.getUser().getFirstName() + " " + progress.getUser().getLastName())
                .totalReadingSeconds(progress.getTotalReadingSeconds())
                .sessionCount(progress.getSessionCount())
                .lastReadAt(progress.getLastReadAt())
                .build();
    }
}
