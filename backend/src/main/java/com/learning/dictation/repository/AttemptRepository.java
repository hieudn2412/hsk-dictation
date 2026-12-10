package com.learning.dictation.repository;

import com.learning.dictation.entity.Attempt;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttemptRepository extends JpaRepository<Attempt, String> {
    /** Guest history: only attempts that were never attached to an account. */
    List<Attempt> findTop20BySessionIdAndUserIdIsNullOrderByCreatedAtDesc(String sessionId);

    Page<Attempt> findByUserId(String userId, Pageable pageable);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Attempt a set a.userId = :userId where a.sessionId = :sessionId and a.userId is null")
    int assignGuestAttempts(@Param("sessionId") String sessionId, @Param("userId") String userId);
}
