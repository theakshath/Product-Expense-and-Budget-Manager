package com.expensemanager;

import com.expensemanager.security.OAuth2AuthenticationSuccessHandler;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GoogleOAuthTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OAuth2AuthenticationSuccessHandler successHandler;

    private OidcUser buildOidcUser(String sub, String email, boolean verified,
                                   String issuer, String audience, Instant expiresAt, String name) {
        Map<String, Object> claims = Map.of(
                "sub", sub,
                "email", email,
                "email_verified", verified,
                "iss", issuer,
                "aud", List.of(audience),
                "name", name
        );
        OidcIdToken idToken = new OidcIdToken(
                "mock-id-token",
                expiresAt.minusSeconds(3600),
                expiresAt,
                claims
        );
        return new DefaultOidcUser(List.of(() -> "ROLE_USER"), idToken);
    }

    @Test
    void validGoogleLoginCreatesEmptyAccountAndSupportsRefreshAndLogout() throws Exception {
        OidcUser oidcUser = buildOidcUser(
                "google-sub-1001", "google.new@example.com", true,
                "https://accounts.google.com", "test-google-client-id",
                Instant.now().plusSeconds(3600), "Google New User"
        );
        OAuth2AuthenticationToken auth = new OAuth2AuthenticationToken(oidcUser, oidcUser.getAuthorities(), "google");

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(req, res, auth);

        assertEquals("http://localhost:5173/oauth/callback", res.getRedirectedUrl());
        Cookie refreshCookie = res.getCookie("refresh_token");
        assertNotNull(refreshCookie);
        assertTrue(refreshCookie.isHttpOnly());

        // Exchange refresh cookie for JWT access token
        MvcResult refreshRes = mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value("google.new@example.com"))
                .andReturn();
        JsonNode refreshJson = objectMapper.readTree(refreshRes.getResponse().getContentAsString());
        String accessToken = refreshJson.get("accessToken").asText();
        Cookie rotatedCookie = refreshRes.getResponse().getCookie("refresh_token");

        // New Google user starts with empty financial records & 12 default categories
        mockMvc.perform(get("/api/dashboard").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIncome").value(0.0))
                .andExpect(jsonPath("$.totalExpenses").value(0.0));

        mockMvc.perform(get("/api/categories").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(12)));

        // Logout revokes refresh token
        mockMvc.perform(post("/api/auth/logout").cookie(rotatedCookie))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/auth/refresh").cookie(rotatedCookie))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidIssuerAudienceExpiredAndUnverifiedEmailAreRejected() throws Exception {
        // Invalid issuer
        OidcUser badIssuer = buildOidcUser("sub-bad-1", "bad1@example.com", true,
                "https://evil.example.com", "test-google-client-id", Instant.now().plusSeconds(3600), "Bad");
        MockHttpServletResponse res1 = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), res1,
                new OAuth2AuthenticationToken(badIssuer, badIssuer.getAuthorities(), "google"));
        assertTrue(res1.getRedirectedUrl().contains("oauthError=invalid_google_issuer"));
        assertNull(res1.getCookie("refresh_token"));

        // Invalid audience
        OidcUser badAud = buildOidcUser("sub-bad-2", "bad2@example.com", true,
                "https://accounts.google.com", "wrong-client-id", Instant.now().plusSeconds(3600), "Bad");
        MockHttpServletResponse res2 = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), res2,
                new OAuth2AuthenticationToken(badAud, badAud.getAuthorities(), "google"));
        assertTrue(res2.getRedirectedUrl().contains("oauthError=invalid_google_audience"));

        // Expired token
        OidcUser expired = buildOidcUser("sub-bad-3", "bad3@example.com", true,
                "https://accounts.google.com", "test-google-client-id", Instant.now().minusSeconds(60), "Bad");
        MockHttpServletResponse res3 = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), res3,
                new OAuth2AuthenticationToken(expired, expired.getAuthorities(), "google"));
        assertTrue(res3.getRedirectedUrl().contains("oauthError=expired_google_token"));

        // Unverified email
        OidcUser unverified = buildOidcUser("sub-bad-4", "bad4@example.com", false,
                "https://accounts.google.com", "test-google-client-id", Instant.now().plusSeconds(3600), "Bad");
        MockHttpServletResponse res4 = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), res4,
                new OAuth2AuthenticationToken(unverified, unverified.getAuthorities(), "google"));
        assertTrue(res4.getRedirectedUrl().contains("oauthError=unverified_google_email"));
    }

    @Test
    void invalidOAuthStateIsRejected() throws Exception {
        mockMvc.perform(get("/api/auth/oauth2/callback/google")
                        .param("code", "fake-code")
                        .param("state", "tampered-state"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("http://localhost:5173/login?oauthError=*"));
    }

    @Test
    void existingEmailNotAutoMergedAndSupportsSecureLinkingAndDuplicateRejection() throws Exception {
        // 1. Register local password user
        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Local User\",\"email\":\"local.link@example.com\",\"password\":\"StrongPass123!\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String localToken = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("accessToken").asText();

        // 2. Unlinked Google login with matching email must NOT auto-merge
        OidcUser matchingEmailGoogle = buildOidcUser(
                "google-sub-local-1", "local.link@example.com", true,
                "https://accounts.google.com", "test-google-client-id",
                Instant.now().plusSeconds(3600), "Local User"
        );
        MockHttpServletResponse noMergeRes = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), noMergeRes,
                new OAuth2AuthenticationToken(matchingEmailGoogle, matchingEmailGoogle.getAuthorities(), "google"));
        assertTrue(noMergeRes.getRedirectedUrl().contains("oauthError=account_exists_link_required"));

        // 3. Authenticated user requests link-intent and links Google securely
        MvcResult linkIntentRes = mockMvc.perform(post("/api/auth/google/link-intent")
                        .header("Authorization", "Bearer " + localToken))
                .andExpect(status().isOk())
                .andReturn();
        Cookie linkCookie = linkIntentRes.getResponse().getCookie(OAuth2AuthenticationSuccessHandler.OAUTH_LINK_COOKIE);
        assertNotNull(linkCookie);

        MockHttpServletRequest linkReq = new MockHttpServletRequest();
        linkReq.setCookies(linkCookie);
        MockHttpServletResponse linkRes = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(linkReq, linkRes,
                new OAuth2AuthenticationToken(matchingEmailGoogle, matchingEmailGoogle.getAuthorities(), "google"));
        assertEquals("http://localhost:5173/settings?google=linked", linkRes.getRedirectedUrl());

        // Identity now listed
        mockMvc.perform(get("/api/auth/identities").header("Authorization", "Bearer " + localToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].provider").value("GOOGLE"));

        // Existing password login still works
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"local.link@example.com\",\"password\":\"StrongPass123!\"}"))
                .andExpect(status().isOk());

        // 4. Another user cannot link the same Google identity
        MvcResult otherRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Other User\",\"email\":\"other.link@example.com\",\"password\":\"StrongPass123!\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String otherToken = objectMapper.readTree(otherRes.getResponse().getContentAsString()).get("accessToken").asText();
        Cookie otherLinkCookie = mockMvc.perform(post("/api/auth/google/link-intent")
                        .header("Authorization", "Bearer " + otherToken))
                .andReturn().getResponse().getCookie(OAuth2AuthenticationSuccessHandler.OAUTH_LINK_COOKIE);

        MockHttpServletRequest dupReq = new MockHttpServletRequest();
        dupReq.setCookies(otherLinkCookie);
        MockHttpServletResponse dupRes = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(dupReq, dupRes,
                new OAuth2AuthenticationToken(matchingEmailGoogle, matchingEmailGoogle.getAuthorities(), "google"));
        assertTrue(dupRes.getRedirectedUrl().contains("oauthError=google_already_linked"));
    }
}
