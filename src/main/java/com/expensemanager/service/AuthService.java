package com.expensemanager.service;

import com.expensemanager.dto.AuthDtos.*;
import com.expensemanager.entity.CategoryEntity;
import com.expensemanager.entity.PasswordResetTokenEntity;
import com.expensemanager.entity.RefreshTokenEntity;
import com.expensemanager.entity.UserEntity;
import com.expensemanager.entity.UserIdentityEntity;
import com.expensemanager.entity.UserSettingsEntity;
import com.expensemanager.exception.ConflictException;
import com.expensemanager.exception.ResourceNotFoundException;
import com.expensemanager.repository.CategoryRepository;
import com.expensemanager.repository.PasswordResetTokenRepository;
import com.expensemanager.repository.RefreshTokenRepository;
import com.expensemanager.repository.UserIdentityRepository;
import com.expensemanager.repository.UserRepository;
import com.expensemanager.repository.UserSettingsRepository;
import com.expensemanager.security.AppProperties;
import com.expensemanager.security.JwtService;
import com.expensemanager.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    public static final String PROVIDER_GOOGLE = "GOOGLE";

    public record AuthResult(AuthResponse response, String rawRefreshToken) {}

    private final UserRepository userRepository;
    private final UserIdentityRepository userIdentityRepository;
    private final UserSettingsRepository settingsRepository;
    private final CategoryRepository categoryRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AppProperties appProperties;
    private final EmailService emailService;
    private final String googleClientId;

    public AuthService(UserRepository userRepository,
                       UserIdentityRepository userIdentityRepository,
                       UserSettingsRepository settingsRepository,
                       CategoryRepository categoryRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordResetTokenRepository resetTokenRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService,
                       AppProperties appProperties,
                       EmailService emailService,
                       @Value("${spring.security.oauth2.client.registration.google.client-id:}") String googleClientId) {
        this.userRepository = userRepository;
        this.userIdentityRepository = userIdentityRepository;
        this.settingsRepository = settingsRepository;
        this.categoryRepository = categoryRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.appProperties = appProperties;
        this.emailService = emailService;
        this.googleClientId = googleClientId;
    }

    @Transactional
    public AuthResult register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email already exists.");
        }

        UserEntity user = new UserEntity();
        user.setEmail(email);
        user.setFullName(req.fullName().trim());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setEnabled(true);
        user = userRepository.save(user);

        UserSettingsEntity settings = new UserSettingsEntity();
        settings.setUser(user);
        settings.setDisplayName(user.getFullName());
        settingsRepository.save(settings);

        seedDefaultCategories(user);

        return issueTokens(user);
    }

    @Transactional
    public AuthResult login(LoginRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        UserEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password."));
        if (user.getPasswordHash() == null || user.getPasswordHash().isBlank()) {
            throw new BadCredentialsException("This account uses Google Sign-In. Please continue with Google.");
        }
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, req.password())
        );
        return issueTokens(user);
    }

    @Transactional
    public AuthResult authenticateOrRegisterGoogleUser(OidcUser oidcUser) {
        ValidatedGoogleIdentity google = validateGoogleOidcUser(oidcUser);

        Optional<UserIdentityEntity> existingIdentity =
                userIdentityRepository.findByProviderAndProviderSubject(PROVIDER_GOOGLE, google.subject());
        if (existingIdentity.isPresent()) {
            return issueTokens(existingIdentity.get().getUser());
        }

        if (userRepository.existsByEmailIgnoreCase(google.email())) {
            throw new ConflictException("account_exists_link_required");
        }

        UserEntity user = new UserEntity();
        user.setEmail(google.email());
        user.setFullName(google.fullName());
        user.setPasswordHash(null);
        user.setEnabled(true);
        user = userRepository.save(user);

        UserSettingsEntity settings = new UserSettingsEntity();
        settings.setUser(user);
        settings.setDisplayName(user.getFullName());
        settingsRepository.save(settings);

        seedDefaultCategories(user);

        UserIdentityEntity identity = new UserIdentityEntity();
        identity.setUser(user);
        identity.setProvider(PROVIDER_GOOGLE);
        identity.setProviderSubject(google.subject());
        identity.setVerifiedEmail(google.email());
        userIdentityRepository.save(identity);

        return issueTokens(user);
    }

    @Transactional
    public AuthResult linkGoogleAccount(UUID userId, OidcUser oidcUser) {
        ValidatedGoogleIdentity google = validateGoogleOidcUser(oidcUser);
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        Optional<UserIdentityEntity> bySubject =
                userIdentityRepository.findByProviderAndProviderSubject(PROVIDER_GOOGLE, google.subject());
        if (bySubject.isPresent()) {
            if (!bySubject.get().getUser().getId().equals(userId)) {
                throw new ConflictException("google_already_linked");
            }
            return issueTokens(user);
        }

        Optional<UserIdentityEntity> byUser =
                userIdentityRepository.findByUserIdAndProvider(userId, PROVIDER_GOOGLE);
        if (byUser.isPresent()) {
            throw new ConflictException("user_already_linked_google");
        }

        UserIdentityEntity identity = new UserIdentityEntity();
        identity.setUser(user);
        identity.setProvider(PROVIDER_GOOGLE);
        identity.setProviderSubject(google.subject());
        identity.setVerifiedEmail(google.email());
        userIdentityRepository.save(identity);

        return issueTokens(user);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listIdentities(UUID userId) {
        return userIdentityRepository.findAllByUserId(userId).stream().map(id -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("provider", id.getProvider());
            m.put("verifiedEmail", id.getVerifiedEmail());
            m.put("createdAt", id.getCreatedAt().toString());
            return m;
        }).toList();
    }

    private record ValidatedGoogleIdentity(String subject, String email, String fullName) {}

    private ValidatedGoogleIdentity validateGoogleOidcUser(OidcUser oidcUser) {
        if (oidcUser == null || oidcUser.getIdToken() == null) {
            throw new IllegalArgumentException("invalid_google_token");
        }
        OidcIdToken idToken = oidcUser.getIdToken();

        String issuer = idToken.getIssuer() != null ? idToken.getIssuer().toString() : "";
        if (!"https://accounts.google.com".equals(issuer) && !"accounts.google.com".equals(issuer)) {
            throw new IllegalArgumentException("invalid_google_issuer");
        }

        List<String> audience = idToken.getAudience();
        if (audience == null || googleClientId == null || googleClientId.isBlank()
                || !audience.contains(googleClientId)) {
            throw new IllegalArgumentException("invalid_google_audience");
        }

        Instant expiresAt = idToken.getExpiresAt();
        if (expiresAt == null || expiresAt.isBefore(Instant.now())) {
            throw new IllegalArgumentException("expired_google_token");
        }

        Boolean emailVerified = idToken.getEmailVerified();
        if (!Boolean.TRUE.equals(emailVerified)) {
            throw new IllegalArgumentException("unverified_google_email");
        }

        String subject = idToken.getSubject();
        String email = idToken.getEmail();
        if (subject == null || subject.isBlank() || email == null || email.isBlank()) {
            throw new IllegalArgumentException("missing_google_claims");
        }

        String name = idToken.getFullName();
        if (name == null || name.isBlank()) {
            name = email.substring(0, email.indexOf('@'));
        }
        return new ValidatedGoogleIdentity(subject.trim(), email.trim().toLowerCase(Locale.ROOT), name.trim());
    }

    @Transactional
    public AuthResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new IllegalArgumentException("Refresh token is missing.");
        }
        String hash = sha256Hex(rawRefreshToken);
        RefreshTokenEntity token = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid refresh token."));

        if (token.isRevoked() || token.getExpiresAt().isBefore(Instant.now())) {
            throw new IllegalArgumentException("Refresh token has expired or been revoked.");
        }

        token.setRevoked(true);
        refreshTokenRepository.save(token);
        return issueTokens(token.getUser());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(sha256Hex(rawRefreshToken))
                .ifPresent(token -> {
                    token.setRevoked(true);
                    refreshTokenRepository.save(token);
                });
    }

    @Transactional
    public void requestPasswordReset(String rawEmail) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        userRepository.findByEmailIgnoreCase(email).ifPresent(user -> {
            String rawToken = generateOpaqueToken();
            PasswordResetTokenEntity entity = new PasswordResetTokenEntity();
            entity.setUser(user);
            entity.setTokenHash(sha256Hex(rawToken));
            entity.setExpiresAt(Instant.now().plus(appProperties.getJwt().getResetTtlMinutes(), ChronoUnit.MINUTES));
            resetTokenRepository.save(entity);

            String resetUrl = appProperties.getFrontend().getUrl() + "/reset-password?token=" + rawToken;
            emailService.sendPasswordResetEmail(user.getEmail(), resetUrl);
        });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest req) {
        String hash = sha256Hex(req.token().trim());
        PasswordResetTokenEntity token = resetTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired password reset token."));

        if (token.getUsedAt() != null || token.getExpiresAt().isBefore(Instant.now())) {
            throw new IllegalArgumentException("Password reset token has expired or already been used.");
        }

        UserEntity user = token.getUser();
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        userRepository.save(user);

        token.setUsedAt(Instant.now());
        resetTokenRepository.save(token);

        refreshTokenRepository.revokeAllByUserId(user.getId());
    }

    private AuthResult issueTokens(UserEntity user) {
        UserPrincipal principal = new UserPrincipal(user);
        String accessToken = jwtService.generateAccessToken(principal);

        String rawRefresh = generateOpaqueToken();
        RefreshTokenEntity refreshEntity = new RefreshTokenEntity();
        refreshEntity.setUser(user);
        refreshEntity.setTokenHash(sha256Hex(rawRefresh));
        refreshEntity.setExpiresAt(Instant.now().plus(appProperties.getJwt().getRefreshTtlDays(), ChronoUnit.DAYS));
        refreshTokenRepository.save(refreshEntity);

        AuthResponse response = new AuthResponse(
                accessToken,
                new UserProfile(user.getId(), user.getEmail(), user.getFullName())
        );
        return new AuthResult(response, rawRefresh);
    }

    public void seedDefaultCategories(UserEntity user) {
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
            CategoryEntity c = new CategoryEntity();
            c.setUser(user);
            c.setName((String) d[0]);
            c.setType((String) d[1]);
            c.setColorHex((String) d[2]);
            c.setDefaultCategory(true);
            categoryRepository.save(c);
        }
    }

    private static String generateOpaqueToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
