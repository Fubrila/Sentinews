package com.sentinews.dto;

import com.sentinews.entity.Article;
import com.sentinews.entity.Sentiment;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class ArticleDTO {
    private Long id;
    private String title;
    private String summary;
    private String content;
    private String url;
    private String imageUrl;
    private String source;
    private String author;
    private String topic;
    private Sentiment sentiment;
    private Instant publishedAt;
    private boolean saved;
    private long viewCount;

    public static ArticleDTO fromEntity(Article article, boolean saved) {
        return ArticleDTO.builder()
                .id(article.getId())
                .title(article.getTitle())
                .summary(article.getSummary())
                .content(article.getContent())
                .url(article.getUrl())
                .imageUrl(article.getImageUrl())
                .source(article.getSource())
                .author(article.getAuthor())
                .topic(article.getTopic())
                .sentiment(article.getSentiment())
                .publishedAt(article.getPublishedAt())
                .viewCount(article.getViewCount())
                .saved(saved)
                .build();
    }
}
