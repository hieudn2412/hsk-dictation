package com.learning.dictation.repository;

import com.learning.dictation.entity.UserIdentity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserIdentityRepository extends JpaRepository<UserIdentity, String> {
    Optional<UserIdentity> findByProviderAndSubject(String provider, String subject);
    List<UserIdentity> findByUserId(String userId);
}
