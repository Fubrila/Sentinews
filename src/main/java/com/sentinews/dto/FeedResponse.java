package com.sentinews.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
@Builder
public class FeedResponse {
    private List<ArticleDTO> articles;
    private SentimentDTO sentiment;
    private int page;
    private int size;
    private long totalElements;
    private int totalPages;
    private boolean hasNext;
    private Map<String, Long> topics;
    private boolean fallbackApplied;
}
