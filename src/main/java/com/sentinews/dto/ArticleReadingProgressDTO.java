package com.sentinews.dto;

import com.sentinews.entity.ArticleReadingProgress;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class ArticleReadingProgressDTO {
    private Long articleId;
    private long totalReadingSeconds;
    private long sessionCount;
    private Instant lastReadAt;

    public static ArticleReadingProgressDTO fromEntity(ArticleReadingProgress progress) {
        return ArticleReadingProgressDTO.builder()
                .articleId(progress.getArticle().getId())
                .totalReadingSeconds(progress.getTotalReadingSeconds())
                .sessionCount(progress.getSessionCount())
                .lastReadAt(progress.getLastReadAt())
                .build();
    }

    public static ArticleReadingProgressDTO empty(Long articleId) {
        return ArticleReadingProgressDTO.builder()
                .articleId(articleId)
                .totalReadingSeconds(0)
                .sessionCount(0)
                .lastReadAt(null)
                .build();
    }
}
