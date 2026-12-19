package com.expensemanager;

import com.expensemanager.entity.UserIdentityEntity;
import com.expensemanager.repository.UserIdentityRepository;
import com.expensemanager.repository.UserRepository;
import com.expensemanager.security.FirebaseTokenVerifier;
import com.expensemanager.security.FirebaseTokenVerifier.FirebaseTokenInvalidException;
import com.expensemanager.security.FirebaseTokenVerifier.VerifiedFirebaseToken;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FirebaseAuthTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserIdentityRepository userIdentityRepository;

    @MockBean
    private FirebaseTokenVerifier firebaseTokenVerifier;

    @Test
    void newFirebaseUserProvisionsEmptyFinancialAccountAndReusesSameUuid() throws Exception {
        String uid = "fb-uid-" + UUID.randomUUID();
        String email = "fbuser-" + UUID.randomUUID() + "@example.com";
        when(firebaseTokenVerifier.verifyIdToken("valid-fb-token-1"))
                .thenReturn(new VerifiedFirebaseToken(uid, email, true, "Firebase User", "password"));

        MvcResult first = mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer valid-fb-token-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.fullName").value("Firebase User"))
                .andReturn();

        UUID internalId = UUID.fromString(objectMapper.readTree(first.getResponse().getContentAsString()).get("id").asText());
        UserIdentityEntity identity = userIdentityRepository
                .findByProviderAndProviderSubject("FIREBASE", uid)
                .orElseThrow();
        assertThat(identity.getUser().getId()).isEqualTo(internalId);

        mockMvc.perform(get("/api/transactions")
                        .header("Authorization", "Bearer valid-fb-token-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));

        // Subsequent request with same Firebase UID resolves the exact same internal UUID
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer valid-fb-token-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(internalId.toString()));
    }

    @Test
    void invalidExpiredAndRevokedFirebaseTokensAreRejectedWith401() throws Exception {
        when(firebaseTokenVerifier.verifyIdToken("invalid-or-revoked-token"))
                .thenThrow(new FirebaseTokenInvalidException("Token expired or revoked"));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer invalid-or-revoked-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Authentication required."));
    }

    @Test
    void matchingEmailNeverAutoMergesAndExplicitLinkPreservesLegacyOwnership() throws Exception {
        String email = "legacy-" + UUID.randomUUID() + "@example.com";
        MvcResult reg = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Legacy Owner",
                                  "email": "%s",
                                  "password": "StrongPassword123!"
                                }
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode regJson = objectMapper.readTree(reg.getResponse().getContentAsString());
        String legacyJwt = regJson.get("accessToken").asText();
        String legacyUserId = regJson.get("user").get("id").asText();

        String fbUid = "fb-link-" + UUID.randomUUID();
        when(firebaseTokenVerifier.verifyIdToken("fb-matching-email-token"))
                .thenReturn(new VerifiedFirebaseToken(fbUid, email, true, "Firebase Name", "google.com"));

        // Attempting to authenticate with unlinked Firebase UID sharing same email -> 409 Conflict (never auto-merged)
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer fb-matching-email-token"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("account_exists_link_required"));

        // Explicit link while authenticated as legacy user -> links Firebase UID to existing internal UUID
        mockMvc.perform(post("/api/auth/firebase/link")
                        .header("Authorization", "Bearer " + legacyJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "idToken": "fb-matching-email-token"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(legacyUserId));

        // Now Firebase token resolves to the preserved legacy user UUID
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer fb-matching-email-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(legacyUserId));
    }

    @Test
    void firebaseUsersHaveStrictCrossAccountIsolation() throws Exception {
        String uidA = "fb-iso-a-" + UUID.randomUUID();
        String uidB = "fb-iso-b-" + UUID.randomUUID();
        when(firebaseTokenVerifier.verifyIdToken("token-a"))
                .thenReturn(new VerifiedFirebaseToken(uidA, "isoa-" + UUID.randomUUID() + "@example.com", true, "User A", "password"));
        when(firebaseTokenVerifier.verifyIdToken("token-b"))
                .thenReturn(new VerifiedFirebaseToken(uidB, "isob-" + UUID.randomUUID() + "@example.com", true, "User B", "google.com"));

        MvcResult catsA = mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer token-a"))
                .andExpect(status().isOk())
                .andReturn();
        String catNameA = objectMapper.readTree(catsA.getResponse().getContentAsString()).get(0).get("name").asText();

        mockMvc.perform(post("/api/transactions")
                        .header("Authorization", "Bearer token-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2026-12-19",
                                  "type": "EXPENSE",
                                  "category": "%s",
                                  "paymentMethod": "UPI",
                                  "amount": 250.00,
                                  "description": "User A private expense"
                                }
                                """.formatted(catNameA)))
                .andExpect(status().isCreated());

        // User B must see 0 transactions
        mockMvc.perform(get("/api/transactions")
                        .header("Authorization", "Bearer token-b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));

        assertThat(userRepository.count()).isGreaterThanOrEqualTo(2);
    }
}
