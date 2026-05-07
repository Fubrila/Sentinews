package com.sentinews.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ImportArticleRequest {

    @NotBlank(message = "Article URL is required")
    @Size(max = 2048, message = "Article URL must not exceed 2048 characters")
    private String url;

    @NotBlank(message = "Category is required")
    @Size(max = 100, message = "Category must not exceed 100 characters")
    private String category;

    @Size(max = 20, message = "Sentiment must not exceed 20 characters")
    private String sentiment;
}
