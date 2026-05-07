package com.sentinews.repository;

import com.sentinews.entity.Article;
import com.sentinews.entity.SavedArticle;
import com.sentinews.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SavedArticleRepository extends JpaRepository<SavedArticle, Long> {
    Optional<SavedArticle> findByUserAndArticle(User user, Article article);

    boolean existsByUserAndArticle(User user, Article article);

    @Query("select sa.article.id from SavedArticle sa where sa.user = :user and sa.article.id in :articleIds")
    List<Long> findSavedArticleIds(@Param("user") User user, @Param("articleIds") Collection<Long> articleIds);

    @Query("select sa from SavedArticle sa where sa.user = :user order by sa.createdAt desc")
    Page<SavedArticle> findAllByUser(@Param("user") User user, Pageable pageable);

    long countByUser(User user);
}
