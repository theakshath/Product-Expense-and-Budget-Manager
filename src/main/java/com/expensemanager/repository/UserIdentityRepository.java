package com.expensemanager.repository;

import com.expensemanager.entity.UserIdentityEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserIdentityRepository extends JpaRepository<UserIdentityEntity, UUID> {
    Optional<UserIdentityEntity> findByProviderAndProviderSubject(String provider, String providerSubject);

    @Query("select ui from UserIdentityEntity ui join fetch ui.user where ui.provider = :provider and ui.providerSubject = :providerSubject")
    Optional<UserIdentityEntity> findByProviderAndProviderSubjectWithUser(@Param("provider") String provider,
                                                                         @Param("providerSubject") String providerSubject);
    Optional<UserIdentityEntity> findByUserIdAndProvider(UUID userId, String provider);
    List<UserIdentityEntity> findAllByUserId(UUID userId);
}
