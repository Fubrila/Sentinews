package com.sentinews.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

@Data
public class PreferencesRequest {
    @NotBlank(message = "Preferred genre is required")
    private String preferredGenre;
    private List<String> topics;
    private String sentimentPreference;
}
