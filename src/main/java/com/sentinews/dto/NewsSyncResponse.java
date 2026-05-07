package com.sentinews.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class NewsSyncResponse {
    private Instant triggeredAt;
    private int totalSources;
    private int successfulSources;
    private int importedCount;
    private int updatedCount;
    private List<NewsSourceStatusDto> sources;
}
