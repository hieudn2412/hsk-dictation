package com.learning.dictation.repository;

import com.learning.dictation.entity.Attempt;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttemptRepository extends JpaRepository<Attempt, String> {
    List<Attempt> findTop20BySessionIdOrderByCreatedAtDesc(String sessionId);
}
