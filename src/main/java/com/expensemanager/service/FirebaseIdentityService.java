package com.expensemanager.service;

import com.expensemanager.entity.CategoryEntity;
import com.expensemanager.entity.UserEntity;
import com.expensemanager.entity.UserIdentityEntity;
import com.expensemanager.entity.UserSettingsEntity;
import com.expensemanager.exception.ConflictException;
import com.expensemanager.exception.ResourceNotFoundException;
import com.expensemanager.repository.CategoryRepository;
import com.expensemanager.repository.UserIdentityRepository;
import com.expensemanager.repository.UserRepository;
import com.expensemanager.repository.UserSettingsRepository;
import com.expensemanager.security.FirebaseTokenVerifier.VerifiedFirebaseToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class FirebaseIdentityService {
    public static final String PROVIDER_FIREBASE = "FIREBASE";

    private final UserRepository userRepository;
    private final UserIdentityRepository userIdentityRepository;
    private final UserSettingsRepository settingsRepository;
    private final CategoryRepository categoryRepository;

    public FirebaseIdentityService(UserRepository userRepository,
                                   UserIdentityRepository userIdentityRepository,
                                   UserSettingsRepository settingsRepository,
                                   CategoryRepository categoryRepository) {
        this.userRepository = userRepository;
        this.userIdentityRepository = userIdentityRepository;
        this.settingsRepository = settingsRepository;
        this.categoryRepository = categoryRepository;
    }

    /**
     * Resolves an existing PostgreSQL user mapped to the Firebase UID, or provisions a new empty
     * financial account. Never automatically merges accounts based on matching email alone.
     */
    @Transactional
    public UserEntity resolveOrProvisionUser(VerifiedFirebaseToken token) {
        if (token == null || token.uid() == null || token.uid().isBlank()) {
            throw new IllegalArgumentException("Verified Firebase token is missing UID.");
        }

        Optional<UserIdentityEntity> existingIdentity =
                userIdentityRepository.findByProviderAndProviderSubject(PROVIDER_FIREBASE, token.uid());
        if (existingIdentity.isPresent()) {
            UUID existingUserId = existingIdentity.get().getUser().getId();
            return userRepository.findById(existingUserId)
                    .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        }

        String normalizedEmail = normalizeEmail(token.email(), token.uid());

        // Security rule: never auto-merge with an existing account purely by matching email.
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("account_exists_link_required");
        }

        String displayName = resolveDisplayName(token.name(), normalizedEmail);

        UserEntity user = new UserEntity();
        user.setEmail(normalizedEmail);
        user.setFullName(displayName);
        user.setPasswordHash(null);
        user.setEnabled(true);
        user = userRepository.save(user);

        UserSettingsEntity settings = new UserSettingsEntity();
        settings.setUser(user);
        settings.setDisplayName(displayName);
        settingsRepository.save(settings);

        seedDefaultCategories(user);

        UserIdentityEntity identity = new UserIdentityEntity();
        identity.setUser(user);
        identity.setProvider(PROVIDER_FIREBASE);
        identity.setProviderSubject(token.uid());
        identity.setVerifiedEmail(token.emailVerified() ? normalizedEmail : normalizedEmail);
        userIdentityRepository.save(identity);

        return user;
    }

    /**
     * Explicitly links a verified Firebase UID to an already-authenticated legacy user account.
     */
    @Transactional
    public UserEntity linkFirebaseIdentity(UUID userId, VerifiedFirebaseToken token) {
        if (token == null || token.uid() == null || token.uid().isBlank()) {
            throw new IllegalArgumentException("Verified Firebase token is missing UID.");
        }

        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        Optional<UserIdentityEntity> byUid =
                userIdentityRepository.findByProviderAndProviderSubject(PROVIDER_FIREBASE, token.uid());
        if (byUid.isPresent()) {
            if (!byUid.get().getUser().getId().equals(userId)) {
                throw new ConflictException("firebase_already_linked");
            }
            return user;
        }

        Optional<UserIdentityEntity> byUser =
                userIdentityRepository.findByUserIdAndProvider(userId, PROVIDER_FIREBASE);
        if (byUser.isPresent()) {
            throw new ConflictException("user_already_linked_firebase");
        }

        UserIdentityEntity identity = new UserIdentityEntity();
        identity.setUser(user);
        identity.setProvider(PROVIDER_FIREBASE);
        identity.setProviderSubject(token.uid());
        identity.setVerifiedEmail(normalizeEmail(token.email(), token.uid()));
        userIdentityRepository.save(identity);

        return user;
    }

    private String normalizeEmail(String email, String uid) {
        if (email != null && !email.isBlank()) {
            return email.trim().toLowerCase(Locale.ROOT);
        }
        return uid.trim().toLowerCase(Locale.ROOT) + "@firebase.local";
    }

    private String resolveDisplayName(String name, String email) {
        if (name != null && !name.isBlank()) {
            String trimmed = name.trim();
            return trimmed.length() > 120 ? trimmed.substring(0, 120) : trimmed;
        }
        int at = email.indexOf('@');
        String prefix = at > 0 ? email.substring(0, at) : "User";
        return prefix.length() > 120 ? prefix.substring(0, 120) : prefix;
    }

    private void seedDefaultCategories(UserEntity user) {
        List<Object[]> defaults = List.of(
                new Object[]{"Food", "EXPENSE", "#F97316"},
                new Object[]{"Travel", "EXPENSE", "#3B82F6"},
                new Object[]{"Shopping", "EXPENSE", "#EC4899"},
                new Object[]{"Education", "EXPENSE", "#8B5CF6"},
                new Object[]{"Entertainment", "EXPENSE", "#EAB308"},
                new Object[]{"Bills", "EXPENSE", "#EF4444"},
                new Object[]{"Healthcare", "EXPENSE", "#10B981"},
                new Object[]{"Others", "BOTH", "#64748B"},
                new Object[]{"Salary", "INCOME", "#059669"},
                new Object[]{"Freelance", "INCOME", "#0EA5E9"},
                new Object[]{"Investment", "INCOME", "#6366F1"},
                new Object[]{"Gift", "INCOME", "#14B8A6"}
        );
        for (Object[] d : defaults) {
            CategoryEntity cat = new CategoryEntity();
            cat.setUser(user);
            cat.setName((String) d[0]);
            cat.setNameNormalized(((String) d[0]).toLowerCase(Locale.ROOT));
            cat.setType((String) d[1]);
            cat.setColorHex((String) d[2]);
            cat.setDefaultCategory(true);
            categoryRepository.save(cat);
        }
    }
}
