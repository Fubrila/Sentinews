package com.sentinews.service;

import com.sentinews.dto.ArticleDTO;
import com.sentinews.dto.ImportArticleRequest;
import com.sentinews.entity.Article;
import com.sentinews.entity.Sentiment;
import com.sentinews.repository.ArticleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.HtmlUtils;

import java.net.URI;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class AdminArticleService {

    private static final Pattern META_TAG_PATTERN = Pattern.compile("<meta\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern TITLE_PATTERN = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern PARAGRAPH_PATTERN = Pattern.compile("<p[^>]*>(.*?)</p>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final String ATTRIBUTE_PATTERN_TEMPLATE = "%s\\s*=\\s*(['\"])(.*?)\\1";
    private static final Pattern TAG_PATTERN = Pattern.compile("<[^>]+>");

    private final ArticleRepository articleRepository;
    private final RestTemplate restTemplate;
    private final AdminAuditService adminAuditService;

    public record ImportedArticlePayload(
            String title,
            String summary,
            String content,
            String url,
            String imageUrl,
            String source,
            String author,
            String category,
            Instant publishedAt,
            String sentiment
    ) {
    }

    public record ImportResult(ArticleDTO article, boolean created) {
    }

    @Transactional
    public ArticleDTO importFromUrl(ImportArticleRequest request, String actorEmail, String actorIp) {
        URI uri = parseUrl(request.getUrl());
        String html = fetchHtml(uri);

        String title = firstNonBlank(
                extractMetaContent(html, "property", "og:title"),
                extractMetaContent(html, "name", "twitter:title"),
                extractTitle(html)
        );

        if (!StringUtils.hasText(title)) {
            throw new RuntimeException("Could not extract a title from the article URL");
        }

        String summary = firstNonBlank(
                extractMetaContent(html, "property", "og:description"),
                extractMetaContent(html, "name", "description"),
                extractMetaContent(html, "name", "twitter:description"),
                extractFirstParagraph(html)
        );
        String content = firstNonBlank(
                extractMetaContent(html, "property", "article:content"),
                extractArticleBody(html),
                summary
        );

        String source = firstNonBlank(
                extractMetaContent(html, "property", "og:site_name"),
                uri.getHost()
        );

        String author = firstNonBlank(
                extractMetaContent(html, "name", "author"),
                extractMetaContent(html, "property", "article:author")
        );

        String imageUrl = firstNonBlank(
                extractMetaContent(html, "property", "og:image"),
                extractMetaContent(html, "name", "twitter:image")
        );

        Instant publishedAt = firstNonNull(
                parseInstant(extractMetaContent(html, "property", "article:published_time")),
                parseInstant(extractMetaContent(html, "property", "og:published_time")),
                parseInstant(extractMetaContent(html, "name", "pubdate")),
                parseInstant(extractMetaContent(html, "name", "publish-date")),
                Instant.now()
        );

        String normalizedTopic = normalizeTopic(request.getCategory());
        Sentiment sentiment = parseSentiment(request.getSentiment())
                .orElseGet(() -> inferSentiment(title, summary));

        ImportResult result = importArticle(new ImportedArticlePayload(
                title,
                summary,
                content,
                uri.toString(),
                imageUrl,
                source,
                author,
                normalizedTopic,
                publishedAt,
                sentiment.name()
        ));

        adminAuditService.logAction(
                actorEmail,
                "ARTICLE_IMPORTED",
                "ARTICLE",
                result.article().getId(),
                "Imported " + result.article().getUrl() + " into category " + result.article().getTopic(),
                actorIp
        );

        return result.article();
    }

    public List<ArticleDTO> recentArticles(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        return articleRepository.findAll(PageRequest.of(0, safeLimit, Sort.by(Sort.Direction.DESC, "publishedAt", "createdAt")))
                .stream()
                .map(article -> ArticleDTO.fromEntity(article, false))
                .toList();
    }

    public long totalArticles() {
        return articleRepository.count();
    }

    public long activeSources() {
        return articleRepository.countDistinctSources();
    }

    @Transactional
    public ImportResult importFromFeed(ImportedArticlePayload payload) {
        return importArticle(payload);
    }

    private URI parseUrl(String rawUrl) {
        try {
            URI uri = URI.create(rawUrl.trim());
            String scheme = uri.getScheme();
            if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
                throw new RuntimeException("Only http and https article URLs are supported");
            }
            if (!StringUtils.hasText(uri.getHost())) {
                throw new RuntimeException("A valid article URL is required");
            }
            return uri;
        } catch (IllegalArgumentException ex) {
            throw new RuntimeException("A valid article URL is required");
        }
    }

    private String fetchHtml(URI uri) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.USER_AGENT, "Mozilla/5.0 SentinewsBot/1.0");
            headers.setAccept(List.of(MediaType.TEXT_HTML, MediaType.ALL));
            ResponseEntity<String> response = restTemplate.exchange(
                    uri,
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    String.class
            );

            String body = response.getBody();
            if (!StringUtils.hasText(body)) {
                throw new RuntimeException("The article page returned no content");
            }
            return body;
        } catch (RestClientException ex) {
            throw new RuntimeException("Unable to fetch the article from the internet");
        }
    }

    private String extractMetaContent(String html, String attributeName, String attributeValue) {
        Matcher matcher = META_TAG_PATTERN.matcher(html);
        while (matcher.find()) {
            String tag = matcher.group();
            String attribute = extractAttribute(tag, attributeName);
            if (!attributeValue.equalsIgnoreCase(attribute)) {
                continue;
            }
            String content = extractAttribute(tag, "content");
            if (StringUtils.hasText(content)) {
                return cleanText(content);
            }
        }
        return null;
    }

    private String extractAttribute(String tag, String attributeName) {
        Pattern pattern = Pattern.compile(
                String.format(ATTRIBUTE_PATTERN_TEMPLATE, Pattern.quote(attributeName)),
                Pattern.CASE_INSENSITIVE | Pattern.DOTALL
        );
        Matcher matcher = pattern.matcher(tag);
        return matcher.find() ? matcher.group(2) : null;
    }

    private String extractTitle(String html) {
        Matcher matcher = TITLE_PATTERN.matcher(html);
        return matcher.find() ? cleanText(matcher.group(1)) : null;
    }

    private String extractFirstParagraph(String html) {
        Matcher matcher = PARAGRAPH_PATTERN.matcher(html);
        while (matcher.find()) {
            String candidate = cleanText(matcher.group(1));
            if (StringUtils.hasText(candidate) && candidate.length() >= 80) {
                return candidate;
            }
        }
        return null;
    }

    private String extractArticleBody(String html) {
        Matcher matcher = PARAGRAPH_PATTERN.matcher(html);
        StringBuilder builder = new StringBuilder();
        int count = 0;
        while (matcher.find() && count < 60) {
            String candidate = cleanText(matcher.group(1));
            if (!StringUtils.hasText(candidate) || candidate.length() < 40) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append("\n\n");
            }
            builder.append(candidate);
            count++;
        }
        return builder.length() == 0 ? null : builder.toString();
    }

    private String cleanText(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        String withoutTags = TAG_PATTERN.matcher(raw).replaceAll(" ");
        String normalized = HtmlUtils.htmlUnescape(withoutTags)
                .replace('\u00A0', ' ')
                .replaceAll("\\s+", " ")
                .trim();
        return StringUtils.hasText(normalized) ? normalized : null;
    }

    private String normalizeTopic(String topic) {
        if (!StringUtils.hasText(topic)) {
            return "general";
        }
        return topic.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeSource(String source) {
        if (!StringUtils.hasText(source)) {
            return null;
        }
        String normalized = source.trim().replaceFirst("^www\\.", "");
        return normalized.toUpperCase(Locale.ROOT).equals(normalized)
                ? normalized
                : normalized.substring(0, 1).toUpperCase(Locale.ROOT) + normalized.substring(1);
    }

    private Optional<Sentiment> parseSentiment(String rawSentiment) {
        if (!StringUtils.hasText(rawSentiment) || "auto".equalsIgnoreCase(rawSentiment.trim())) {
            return Optional.empty();
        }
        String normalized = rawSentiment.trim().toUpperCase(Locale.ROOT);
        for (Sentiment value : Sentiment.values()) {
            if (value.name().equals(normalized)) {
                return Optional.of(value);
            }
        }
        throw new RuntimeException("Sentiment must be POSITIVE, NEGATIVE, NEUTRAL, or AUTO");
    }

    private Sentiment inferSentiment(String title, String summary) {
        String text = (firstNonBlank(title, "") + " " + firstNonBlank(summary, "")).toLowerCase(Locale.ROOT);

        int positive = countMatches(text, "growth", "gain", "record", "breakthrough", "improve", "success", "surge", "win", "boost", "expand", "strong");
        int negative = countMatches(text, "crisis", "drop", "fall", "loss", "war", "attack", "death", "fraud", "lawsuit", "decline", "risk", "cut");

        if (positive > negative && positive > 0) {
            return Sentiment.POSITIVE;
        }
        if (negative > positive && negative > 0) {
            return Sentiment.NEGATIVE;
        }
        return Sentiment.NEUTRAL;
    }

    private int countMatches(String text, String... keywords) {
        int count = 0;
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                count++;
            }
        }
        return count;
    }

    private Instant parseInstant(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException ignored) {
        }
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException ignored) {
        }
        try {
            return ZonedDateTime.parse(value).toInstant();
        } catch (DateTimeParseException ignored) {
        }
        return null;
    }

    private String limit(String value, int max) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    @SafeVarargs
    private final <T> T firstNonNull(T... values) {
        for (T value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private ImportResult importArticle(ImportedArticlePayload payload) {
        URI uri = parseUrl(payload.url());
        Article article = articleRepository.findByUrl(uri.toString()).orElse(null);
        boolean created = article == null;
        if (article == null) {
            article = new Article();
        }

        String normalizedTitle = firstNonBlank(payload.title());
        if (!StringUtils.hasText(normalizedTitle)) {
            throw new RuntimeException("Imported article is missing a title");
        }

        String normalizedSummary = firstNonBlank(payload.summary());
        String normalizedContent = firstNonBlank(payload.content(), normalizedSummary);
        String normalizedSource = firstNonBlank(payload.source(), uri.getHost());
        String normalizedTopic = normalizeTopic(payload.category());
        Sentiment sentiment = parseSentiment(payload.sentiment())
                .orElseGet(() -> inferSentiment(normalizedTitle, normalizedSummary));

        article.setTitle(limit(normalizedTitle, 512));
        article.setSummary(limit(normalizedSummary, 4000));
        article.setContent(limit(normalizedContent, 100000));
        article.setUrl(limit(uri.toString(), 2048));
        article.setImageUrl(limit(payload.imageUrl(), 2048));
        article.setSource(limit(normalizeSource(normalizedSource), 255));
        article.setAuthor(limit(payload.author(), 255));
        article.setTopic(limit(normalizedTopic, 100));
        article.setSentiment(sentiment);
        article.setPublishedAt(payload.publishedAt() != null ? payload.publishedAt() : Instant.now());

        Article saved = articleRepository.save(article);
        return new ImportResult(ArticleDTO.fromEntity(saved, false), created);
    }
}
