package com.expensemanager.repository;

import com.expensemanager.entity.UserIdentityEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserIdentityRepository extends JpaRepository<UserIdentityEntity, UUID> {
    Optional<UserIdentityEntity> findByProviderAndProviderSubject(String provider, String providerSubject);
    Optional<UserIdentityEntity> findByUserIdAndProvider(UUID userId, String provider);
    List<UserIdentityEntity> findAllByUserId(UUID userId);
}
