package com.sentinews.repository;

import com.sentinews.entity.Article;
import com.sentinews.entity.Sentiment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ArticleRepository extends JpaRepository<Article, Long> {

    Optional<Article> findByUrl(String url);

    @Query("""
            select a from Article a
            where (:topicsSize = 0 or a.topic in :topics)
              and (:sentiment is null or a.sentiment = :sentiment)
            """)
    Page<Article> findFeed(
            @Param("topics") List<String> topics,
            @Param("topicsSize") int topicsSize,
            @Param("sentiment") Sentiment sentiment,
            Pageable pageable
    );

    @Query("""
            select a from Article a
            where (:topicsSize = 0 or a.topic in :topics)
              and (:sentiment is null or a.sentiment = :sentiment)
              and (lower(a.title) like lower(concat('%', :search, '%'))
                   or lower(a.summary) like lower(concat('%', :search, '%')))
            """)
    Page<Article> findFeed(
            @Param("topics") List<String> topics,
            @Param("topicsSize") int topicsSize,
            @Param("sentiment") Sentiment sentiment,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("""
            select a.sentiment as sentiment, count(a) as total
            from Article a
            where (:topicsSize = 0 or a.topic in :topics)
              and (:sentiment is null or a.sentiment = :sentiment)
            group by a.sentiment
            """)
    List<Object[]> sentimentCounts(
            @Param("topics") List<String> topics,
            @Param("topicsSize") int topicsSize,
            @Param("sentiment") Sentiment sentiment
    );

    @Query("""
            select a.sentiment as sentiment, count(a) as total
            from Article a
            where (:topicsSize = 0 or a.topic in :topics)
              and (:sentiment is null or a.sentiment = :sentiment)
              and (lower(a.title) like lower(concat('%', :search, '%'))
                   or lower(a.summary) like lower(concat('%', :search, '%')))
            group by a.sentiment
            """)
    List<Object[]> sentimentCounts(
            @Param("topics") List<String> topics,
            @Param("topicsSize") int topicsSize,
            @Param("sentiment") Sentiment sentiment,
            @Param("search") String search
    );

    @Query("""
            select a.topic as topic, count(a) as total
            from Article a
            where a.topic is not null
            group by a.topic
            order by count(a) desc
            """)
    List<Object[]> topicCounts(Pageable pageable);

    @Query("""
            select a from Article a
            where a.publishedAt <= :asOf
            order by a.publishedAt desc
            """)
    List<Article> findRecent(@Param("asOf") Instant asOf, Pageable pageable);

    @Query("""
            select count(distinct a.source)
            from Article a
            where a.source is not null and trim(a.source) <> ''
            """)
    long countDistinctSources();
}
