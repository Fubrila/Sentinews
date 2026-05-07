package com.sentinews.repository;

import com.sentinews.entity.Article;
import com.sentinews.entity.ArticleReadingProgress;
import com.sentinews.entity.User;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ArticleReadingProgressRepository extends JpaRepository<ArticleReadingProgress, Long> {
    Optional<ArticleReadingProgress> findByUserAndArticle(User user, Article article);

    @Query("""
            select arp
            from ArticleReadingProgress arp
            join fetch arp.user
            join fetch arp.article
            order by coalesce(arp.lastReadAt, arp.updatedAt) desc, arp.updatedAt desc
            """)
    List<ArticleReadingProgress> findRecent(Pageable pageable);
}
