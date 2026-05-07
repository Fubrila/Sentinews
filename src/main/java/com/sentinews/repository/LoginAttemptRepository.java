package com.sentinews.repository;

import com.sentinews.entity.LoginAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;

public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, Long> {
    long countByCreatedAtAfter(Instant since);

    @Query("select avg(l.durationMs) from LoginAttempt l " +
            "where l.success = true and l.durationMs is not null and l.createdAt >= :since")
    Double averageDurationMsSince(@Param("since") Instant since);

    List<LoginAttempt> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
