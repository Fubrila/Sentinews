package com.sentinews.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class AuditLogResponse {
    private String filePath;
    private Instant lastModified;
    private List<String> lines;
}
