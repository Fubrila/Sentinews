package com.sentinews.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SentimentDTO {
    private long positive;
    private long negative;
    private long neutral;
    private long total;
}
