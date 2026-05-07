package com.sentinews.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "app.news-import")
public class NewsImportProperties {

    private boolean enabled = true;
    private long fixedDelayMs = 900_000L;
    private List<Source> sources = new ArrayList<>();

    @Data
    public static class Source {
        private String name;
        private String url;
        private String category;
        private String sourceLabel;
        private boolean enabled = true;
    }
}
