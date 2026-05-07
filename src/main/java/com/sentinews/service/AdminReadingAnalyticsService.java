package com.sentinews.service;

import com.sentinews.dto.AdminReadingAnalyticsDto;
import com.sentinews.repository.ArticleReadingProgressRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminReadingAnalyticsService {

    private final ArticleReadingProgressRepository articleReadingProgressRepository;

    public List<AdminReadingAnalyticsDto> recent(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 100));
        return articleReadingProgressRepository.findRecent(PageRequest.of(0, safeLimit)).stream()
                .map(AdminReadingAnalyticsDto::fromEntity)
                .toList();
    }
}
