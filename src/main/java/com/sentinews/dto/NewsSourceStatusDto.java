package com.sentinews.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class NewsSourceStatusDto {
    private String name;
    private String url;
    private String category;
    private boolean enabled;
    private String sourceLabel;
    private Instant lastSyncAt;
    private String lastStatus;
    private String lastMessage;
    private int importedCount;
    private int updatedCount;
}
