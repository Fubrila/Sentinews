package com.sentinews.service;

import com.sentinews.dto.ArticleDTO;
import com.sentinews.dto.ArticleReadingProgressDTO;
import com.sentinews.dto.FeedResponse;
import com.sentinews.dto.PreferencesRequest;
import com.sentinews.dto.ReadingTimeRequest;
import com.sentinews.dto.SentimentDTO;
import com.sentinews.entity.Article;
import com.sentinews.entity.ArticleReadingProgress;
import com.sentinews.entity.SavedArticle;
import com.sentinews.entity.Sentiment;
import com.sentinews.entity.User;
import com.sentinews.repository.ArticleRepository;
import com.sentinews.repository.ArticleReadingProgressRepository;
import com.sentinews.repository.SavedArticleRepository;
import com.sentinews.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserDashboardService {

    private final UserRepository userRepository;
    private final ArticleRepository articleRepository;
    private final ArticleReadingProgressRepository articleReadingProgressRepository;
    private final SavedArticleRepository savedArticleRepository;

    public FeedResponse getFeed(String email, int page, int size, String topic, String sentiment, String search) {
        User user = requireUser(email);
        Preferences preferences = Preferences.fromUser(user);

        List<String> topics = resolveTopics(preferences, topic);
        boolean explicitTopic = StringUtils.hasText(topic);
        String preferenceSentiment = normalizeSentiment(preferences.sentimentPreference());
        String effectiveSentiment = StringUtils.hasText(sentiment) ? sentiment : preferenceSentiment;
        Sentiment sentimentFilter = parseSentiment(effectiveSentiment);
        String searchTerm = StringUtils.hasText(search) ? search.trim() : null;

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "publishedAt", "createdAt"));
        Page<Article> feedPage = StringUtils.hasText(searchTerm)
                ? articleRepository.findFeed(topics, topics.size(), sentimentFilter, searchTerm, pageable)
                : articleRepository.findFeed(topics, topics.size(), sentimentFilter, pageable);
        boolean fallbackApplied = false;

        if (feedPage.isEmpty() && !explicitTopic && !StringUtils.hasText(searchTerm) && !topics.isEmpty()) {
            feedPage = articleRepository.findFeed(Collections.emptyList(), 0, sentimentFilter, pageable);
            fallbackApplied = true;
            topics = Collections.emptyList();
        }

        Map<Long, Boolean> savedMap = resolveSavedMap(user, feedPage);
        List<ArticleDTO> articles = feedPage.stream()
                .map(article -> ArticleDTO.fromEntity(article, savedMap.getOrDefault(article.getId(), false)))
                .toList();

        SentimentDTO sentimentSummary = summarizeSentiment(topics, sentimentFilter, searchTerm);

        Map<String, Long> topicCounts = articleRepository.topicCounts(PageRequest.of(0, 8))
                .stream()
                .collect(Collectors.toMap(
                        row -> String.valueOf(row[0]),
                        row -> ((Number) row[1]).longValue(),
                        (a, b) -> a,
                        LinkedHashMap::new
                ));

        return FeedResponse.builder()
                .articles(articles)
                .sentiment(sentimentSummary)
                .page(feedPage.getNumber())
                .size(feedPage.getSize())
                .totalElements(feedPage.getTotalElements())
                .totalPages(feedPage.getTotalPages())
                .hasNext(feedPage.hasNext())
                .topics(topicCounts)
                .fallbackApplied(fallbackApplied)
                .build();
    }

    public ArticleDTO getArticle(String email, Long articleId) {
        User user = requireUser(email);
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new RuntimeException("Article not found"));
        boolean saved = savedArticleRepository.existsByUserAndArticle(user, article);
        return ArticleDTO.fromEntity(article, saved);
    }

    @Transactional
    public void saveArticle(String email, Long articleId) {
        User user = requireUser(email);
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new RuntimeException("Article not found"));

        if (savedArticleRepository.existsByUserAndArticle(user, article)) {
            return;
        }

        savedArticleRepository.save(SavedArticle.builder().user(user).article(article).build());
    }

    @Transactional
    public void removeSavedArticle(String email, Long articleId) {
        User user = requireUser(email);
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new RuntimeException("Article not found"));
        savedArticleRepository.findByUserAndArticle(user, article).ifPresent(saved -> {
            savedArticleRepository.delete(saved);
        });
    }

    public List<ArticleDTO> getSaved(String email, int page, int size) {
        User user = requireUser(email);
        Page<SavedArticle> savedPage = savedArticleRepository.findAllByUser(
                user, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))
        );
        return savedPage.stream()
                .map(saved -> ArticleDTO.fromEntity(saved.getArticle(), true))
                .toList();
    }

    @Transactional
    public void recordView(String email, Long articleId) {
        requireUser(email);
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new RuntimeException("Article not found"));
        article.setViewCount(article.getViewCount() + 1);
        articleRepository.save(article);
    }

    public ArticleReadingProgressDTO getReadingProgress(String email, Long articleId) {
        User user = requireUser(email);
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new RuntimeException("Article not found"));
        return articleReadingProgressRepository.findByUserAndArticle(user, article)
                .map(ArticleReadingProgressDTO::fromEntity)
                .orElseGet(() -> ArticleReadingProgressDTO.empty(articleId));
    }

    @Transactional
    public ArticleReadingProgressDTO addReadingTime(String email, Long articleId, ReadingTimeRequest request) {
        User user = requireUser(email);
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new RuntimeException("Article not found"));

        long durationSeconds = request.getDurationSeconds();
        ArticleReadingProgress progress = articleReadingProgressRepository.findByUserAndArticle(user, article)
                .orElseGet(() -> ArticleReadingProgress.builder()
                        .user(user)
                        .article(article)
                        .build());

        Instant now = Instant.now();
        progress.setTotalReadingSeconds(progress.getTotalReadingSeconds() + durationSeconds);
        if (progress.getLastReadAt() == null || progress.getLastReadAt().isBefore(now.minusSeconds(30 * 60))) {
            progress.setSessionCount(progress.getSessionCount() + 1);
        }
        progress.setLastReadAt(now);

        ArticleReadingProgress saved = articleReadingProgressRepository.save(progress);
        return ArticleReadingProgressDTO.fromEntity(saved);
    }

    public Map<String, Object> getPreferences(String email) {
        User user = requireUser(email);
        return new HashMap<>(user.getPreferences());
    }

    @Transactional
    public Map<String, Object> updatePreferences(String email, PreferencesRequest request) {
        User user = requireUser(email);
        Map<String, Object> preferences = user.getPreferences() == null ? new HashMap<>() : new HashMap<>(user.getPreferences());
        preferences.put("preferredGenre", request.getPreferredGenre().trim().toLowerCase(Locale.ROOT));
        if (request.getTopics() != null) {
            preferences.put("topics", request.getTopics().stream()
                    .filter(StringUtils::hasText)
                    .map(value -> value.trim().toLowerCase(Locale.ROOT))
                    .distinct()
                    .toArray(String[]::new));
        }
        if (StringUtils.hasText(request.getSentimentPreference())) {
            preferences.put("sentimentPreference", request.getSentimentPreference().trim().toLowerCase(Locale.ROOT));
        }
        user.setPreferences(preferences);
        userRepository.save(user);
        return preferences;
    }

    public List<ArticleDTO> getRecentMock(int limit) {
        List<Article> articles = articleRepository.findRecent(Instant.now(), PageRequest.of(0, limit));
        return articles.stream().map(article -> ArticleDTO.fromEntity(article, false)).toList();
    }

    private User requireUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    private Map<Long, Boolean> resolveSavedMap(User user, Page<Article> feedPage) {
        if (feedPage.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> ids = feedPage.stream().map(Article::getId).toList();
        List<Long> savedIds = savedArticleRepository.findSavedArticleIds(user, ids);
        return savedIds.stream().collect(Collectors.toMap(id -> id, id -> true));
    }

    private SentimentDTO summarizeSentiment(List<String> topics, Sentiment sentiment, String search) {
        List<Object[]> rawCounts = StringUtils.hasText(search)
                ? articleRepository.sentimentCounts(topics, topics.size(), sentiment, search)
                : articleRepository.sentimentCounts(topics, topics.size(), sentiment);
        long positive = 0;
        long negative = 0;
        long neutral = 0;
        for (Object[] row : rawCounts) {
            Sentiment sentimentKey = (Sentiment) row[0];
            long total = ((Number) row[1]).longValue();
            if (sentimentKey == Sentiment.POSITIVE) {
                positive = total;
            } else if (sentimentKey == Sentiment.NEGATIVE) {
                negative = total;
            } else {
                neutral = total;
            }
        }
        long total = positive + negative + neutral;
        return SentimentDTO.builder()
                .positive(positive)
                .negative(negative)
                .neutral(neutral)
                .total(total)
                .build();
    }

    private List<String> resolveTopics(Preferences preferences, String topic) {
        if (StringUtils.hasText(topic)) {
            String normalized = topic.trim().toLowerCase(Locale.ROOT);
            if ("all".equals(normalized)) {
                return Collections.emptyList();
            }
            return List.of(normalized);
        }
        if (preferences.topics().isEmpty()) {
            return Collections.emptyList();
        }
        return preferences.topics().stream()
                .map(value -> value.trim().toLowerCase(Locale.ROOT))
                .distinct()
                .toList();
    }

    private Sentiment parseSentiment(String sentiment) {
        if (!StringUtils.hasText(sentiment)) {
            return null;
        }
        String normalized = sentiment.trim().toUpperCase(Locale.ROOT);
        for (Sentiment value : Sentiment.values()) {
            if (value.name().equals(normalized)) {
                return value;
            }
        }
        return null;
    }

    private String normalizeSentiment(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private record Preferences(String preferredGenre, Set<String> topics, String sentimentPreference) {
        static Preferences fromUser(User user) {
            Map<String, Object> prefs = user.getPreferences() == null ? new HashMap<>() : user.getPreferences();
            String preferred = asString(prefs.get("preferredGenre"));
            String sentiment = asString(prefs.get("sentimentPreference"));
            Set<String> topics = asStringSet(prefs.get("topics"));
            return new Preferences(preferred, topics, sentiment);
        }

        private static String asString(Object value) {
            return value == null ? null : String.valueOf(value);
        }

        private static Set<String> asStringSet(Object value) {
            if (value == null) {
                return Collections.emptySet();
            }
            if (value instanceof String[] array) {
                return Set.of(array);
            }
            if (value instanceof List<?> list) {
                return list.stream().map(String::valueOf).collect(Collectors.toSet());
            }
            return Set.of(String.valueOf(value));
        }
    }
}
