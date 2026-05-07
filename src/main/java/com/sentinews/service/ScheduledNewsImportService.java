package com.sentinews.service;

import com.sentinews.config.NewsImportProperties;
import com.sentinews.dto.NewsSourceStatusDto;
import com.sentinews.dto.NewsSyncResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.net.URI;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class ScheduledNewsImportService {

    private final NewsImportProperties newsImportProperties;
    private final RestTemplate restTemplate;
    private final AdminArticleService adminArticleService;
    private final AdminAuditService adminAuditService;

    private final Map<String, NewsSourceStatusDto> sourceStatuses = new ConcurrentHashMap<>();

    @Scheduled(fixedDelayString = "${app.news-import.fixed-delay-ms:900000}")
    public void scheduledSync() {
        if (!newsImportProperties.isEnabled()) {
            return;
        }

        try {
            syncAllSources("SYSTEM", "SYSTEM");
        } catch (RuntimeException ex) {
            log.warn("Scheduled news import failed", ex);
        }
    }

    public NewsSyncResponse syncAllSources(String actorEmail, String actorIp) {
        List<NewsImportProperties.Source> sources = newsImportProperties.getSources() == null
                ? List.of()
                : newsImportProperties.getSources().stream()
                .filter(NewsImportProperties.Source::isEnabled)
                .toList();

        int successfulSources = 0;
        int importedCount = 0;
        int updatedCount = 0;

        for (NewsImportProperties.Source source : sources) {
            SourceSyncResult result = syncSource(source, actorEmail, actorIp);
            if ("SUCCESS".equals(result.status().getLastStatus())) {
                successfulSources++;
            }
            importedCount += result.status().getImportedCount();
            updatedCount += result.status().getUpdatedCount();
        }

        return NewsSyncResponse.builder()
                .triggeredAt(Instant.now())
                .totalSources(sources.size())
                .successfulSources(successfulSources)
                .importedCount(importedCount)
                .updatedCount(updatedCount)
                .sources(getSourceStatuses())
                .build();
    }

    public List<NewsSourceStatusDto> getSourceStatuses() {
        List<NewsSourceStatusDto> statuses = new ArrayList<>();
        for (NewsImportProperties.Source source : newsImportProperties.getSources()) {
            statuses.add(sourceStatuses.getOrDefault(source.getName(), defaultStatus(source)));
        }
        statuses.sort(Comparator.comparing(NewsSourceStatusDto::getName, String.CASE_INSENSITIVE_ORDER));
        return statuses;
    }

    private SourceSyncResult syncSource(NewsImportProperties.Source source, String actorEmail, String actorIp) {
        Instant now = Instant.now();
        try {
            String xml = fetchFeed(source.getUrl());
            FeedPayload payload = parseFeed(xml, source);

            int imported = 0;
            int updated = 0;
            for (AdminArticleService.ImportedArticlePayload article : payload.articles()) {
                AdminArticleService.ImportResult result = adminArticleService.importFromFeed(article);
                if (result.created()) {
                    imported++;
                } else {
                    updated++;
                }
            }

            String sourceLabel = StringUtils.hasText(source.getSourceLabel()) ? source.getSourceLabel() : payload.sourceLabel();
            NewsSourceStatusDto status = NewsSourceStatusDto.builder()
                    .name(source.getName())
                    .url(source.getUrl())
                    .category(normalizeCategory(source.getCategory()))
                    .enabled(source.isEnabled())
                    .sourceLabel(sourceLabel)
                    .lastSyncAt(now)
                    .lastStatus("SUCCESS")
                    .lastMessage("Imported " + imported + " new and updated " + updated + " existing articles.")
                    .importedCount(imported)
                    .updatedCount(updated)
                    .build();
            sourceStatuses.put(source.getName(), status);

            adminAuditService.logAction(
                    actorEmail,
                    "NEWS_SOURCE_SYNCED",
                    "NEWS_SOURCE",
                    null,
                    "Synced source " + source.getName() + " with " + imported + " new and " + updated + " updated articles",
                    actorIp
            );
            return new SourceSyncResult(status);
        } catch (RuntimeException ex) {
            NewsSourceStatusDto status = NewsSourceStatusDto.builder()
                    .name(source.getName())
                    .url(source.getUrl())
                    .category(normalizeCategory(source.getCategory()))
                    .enabled(source.isEnabled())
                    .sourceLabel(source.getSourceLabel())
                    .lastSyncAt(now)
                    .lastStatus("FAILED")
                    .lastMessage(ex.getMessage())
                    .importedCount(0)
                    .updatedCount(0)
                    .build();
            sourceStatuses.put(source.getName(), status);

            adminAuditService.logAction(
                    actorEmail,
                    "NEWS_SOURCE_SYNC_FAILED",
                    "NEWS_SOURCE",
                    null,
                    "Failed syncing source " + source.getName() + ": " + ex.getMessage(),
                    actorIp
            );
            return new SourceSyncResult(status);
        }
    }

    private String fetchFeed(String url) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.USER_AGENT, "Mozilla/5.0 SentinewsFeedBot/1.0");
            headers.setAccept(List.of(MediaType.APPLICATION_XML, MediaType.TEXT_XML, MediaType.ALL));
            ResponseEntity<String> response = restTemplate.exchange(
                    URI.create(url),
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    String.class
            );
            if (!StringUtils.hasText(response.getBody())) {
                throw new RuntimeException("Feed returned no XML content");
            }
            return response.getBody();
        } catch (IllegalArgumentException ex) {
            throw new RuntimeException("Feed URL is invalid");
        } catch (RestClientException ex) {
            throw new RuntimeException("Unable to fetch RSS feed");
        }
    }

    private FeedPayload parseFeed(String xml, NewsImportProperties.Source source) {
        Document document = parseXml(xml);
        Element root = document.getDocumentElement();
        if (root == null) {
            throw new RuntimeException("Feed XML is empty");
        }

        String rootName = root.getTagName().toLowerCase(Locale.ROOT);
        if (rootName.contains("feed")) {
            return parseAtomFeed(root, source);
        }
        return parseRssFeed(root, source);
    }

    private FeedPayload parseRssFeed(Element root, NewsImportProperties.Source source) {
        Element channel = firstChild(root, "channel");
        if (channel == null) {
            throw new RuntimeException("RSS feed is missing a channel");
        }

        String sourceLabel = firstNonBlank(source.getSourceLabel(), childText(channel, "title"), source.getName());
        List<AdminArticleService.ImportedArticlePayload> articles = new ArrayList<>();
        NodeList itemNodes = channel.getElementsByTagName("item");
        for (int i = 0; i < itemNodes.getLength(); i++) {
            Node node = itemNodes.item(i);
            if (!(node instanceof Element item)) {
                continue;
            }
            String title = firstNonBlank(childText(item, "title"));
            String link = firstNonBlank(childText(item, "link"));
            if (!StringUtils.hasText(title) || !StringUtils.hasText(link)) {
                continue;
            }

            articles.add(new AdminArticleService.ImportedArticlePayload(
                    title,
                    firstNonBlank(childText(item, "description"), childText(item, "content:encoded")),
                    firstNonBlank(childText(item, "content:encoded"), childText(item, "description")),
                    link,
                    firstNonBlank(extractMediaUrl(item), extractEnclosureUrl(item)),
                    sourceLabel,
                    firstNonBlank(childText(item, "author"), childText(item, "dc:creator")),
                    normalizeCategory(source.getCategory()),
                    parseDate(firstNonBlank(childText(item, "pubDate"), childText(item, "dc:date"))),
                    null
            ));
        }

        return new FeedPayload(sourceLabel, articles);
    }

    private FeedPayload parseAtomFeed(Element root, NewsImportProperties.Source source) {
        String sourceLabel = firstNonBlank(source.getSourceLabel(), childText(root, "title"), source.getName());
        List<AdminArticleService.ImportedArticlePayload> articles = new ArrayList<>();
        NodeList entryNodes = root.getElementsByTagNameNS("*", "entry");
        for (int i = 0; i < entryNodes.getLength(); i++) {
            Node node = entryNodes.item(i);
            if (!(node instanceof Element entry)) {
                continue;
            }
            String title = firstNonBlank(childText(entry, "title"));
            String link = extractAtomLink(entry);
            if (!StringUtils.hasText(title) || !StringUtils.hasText(link)) {
                continue;
            }

            articles.add(new AdminArticleService.ImportedArticlePayload(
                    title,
                    firstNonBlank(childText(entry, "summary"), childText(entry, "content")),
                    firstNonBlank(childText(entry, "content"), childText(entry, "summary")),
                    link,
                    null,
                    sourceLabel,
                    firstNonBlank(childText(entry, "author"), childText(entry, "name")),
                    normalizeCategory(source.getCategory()),
                    parseDate(firstNonBlank(childText(entry, "published"), childText(entry, "updated"))),
                    null
            ));
        }

        return new FeedPayload(sourceLabel, articles);
    }

    private Document parseXml(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setNamespaceAware(true);

            DocumentBuilder builder = factory.newDocumentBuilder();
            return builder.parse(new InputSource(new StringReader(xml)));
        } catch (Exception ex) {
            throw new RuntimeException("Unable to parse RSS feed");
        }
    }

    private Element firstChild(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        if (nodes.getLength() == 0 || !(nodes.item(0) instanceof Element element)) {
            return null;
        }
        return element;
    }

    private String childText(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        if (nodes.getLength() == 0) {
            return null;
        }
        return normalizeText(nodes.item(0).getTextContent());
    }

    private String extractMediaUrl(Element item) {
        NodeList mediaNodes = item.getElementsByTagName("media:content");
        if (mediaNodes.getLength() == 0) {
            mediaNodes = item.getElementsByTagName("media:thumbnail");
        }
        if (mediaNodes.getLength() == 0 || !(mediaNodes.item(0) instanceof Element element)) {
            return null;
        }
        return normalizeText(element.getAttribute("url"));
    }

    private String extractEnclosureUrl(Element item) {
        NodeList nodes = item.getElementsByTagName("enclosure");
        if (nodes.getLength() == 0 || !(nodes.item(0) instanceof Element element)) {
            return null;
        }
        return normalizeText(element.getAttribute("url"));
    }

    private String extractAtomLink(Element entry) {
        NodeList links = entry.getElementsByTagNameNS("*", "link");
        for (int i = 0; i < links.getLength(); i++) {
            if (!(links.item(i) instanceof Element link)) {
                continue;
            }
            String rel = normalizeText(link.getAttribute("rel"));
            if (!StringUtils.hasText(rel) || "alternate".equalsIgnoreCase(rel)) {
                String href = normalizeText(link.getAttribute("href"));
                if (StringUtils.hasText(href)) {
                    return href;
                }
            }
        }
        return null;
    }

    private Instant parseDate(String value) {
        if (!StringUtils.hasText(value)) {
            return Instant.now();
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
        try {
            return java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME.parse(value, Instant::from);
        } catch (DateTimeParseException ignored) {
        }
        return Instant.now();
    }

    private NewsSourceStatusDto defaultStatus(NewsImportProperties.Source source) {
        return NewsSourceStatusDto.builder()
                .name(source.getName())
                .url(source.getUrl())
                .category(normalizeCategory(source.getCategory()))
                .enabled(source.isEnabled())
                .sourceLabel(source.getSourceLabel())
                .lastStatus("IDLE")
                .lastMessage("Waiting for the first sync.")
                .importedCount(0)
                .updatedCount(0)
                .build();
    }

    private String normalizeCategory(String value) {
        if (!StringUtils.hasText(value)) {
            return "world";
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeText(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.replace('\u00A0', ' ').replaceAll("\\s+", " ").trim();
        return StringUtils.hasText(normalized) ? normalized : null;
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private record FeedPayload(String sourceLabel, List<AdminArticleService.ImportedArticlePayload> articles) {
    }

    private record SourceSyncResult(NewsSourceStatusDto status) {
    }
}
