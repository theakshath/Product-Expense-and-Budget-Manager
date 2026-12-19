package com.expensemanager.security;

import com.expensemanager.service.AuthService;
import com.expensemanager.service.AuthService.AuthResult;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

@Component
public class OAuth2AuthenticationSuccessHandler implements AuthenticationSuccessHandler {
    public static final String OAUTH_LINK_COOKIE = "oauth_link_token";

    private final AuthService authService;
    private final JwtService jwtService;
    private final AppProperties appProperties;
    private final HttpCookieOAuth2AuthorizationRequestRepository authRequestRepository;

    public OAuth2AuthenticationSuccessHandler(@Lazy AuthService authService,
                                              JwtService jwtService,
                                              AppProperties appProperties,
                                              HttpCookieOAuth2AuthorizationRequestRepository authRequestRepository) {
        this.authService = authService;
        this.jwtService = jwtService;
        this.appProperties = appProperties;
        this.authRequestRepository = authRequestRepository;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        authRequestRepository.removeAuthorizationRequestCookies(response);
        String frontendUrl = appProperties.getFrontend().getUrl();

        if (!(authentication.getPrincipal() instanceof OidcUser oidcUser)) {
            response.sendRedirect(frontendUrl + "/login?oauthError=invalid_google_token");
            return;
        }

        Optional<String> linkToken = getCookieValue(request, OAUTH_LINK_COOKIE);
        clearCookie(response, OAUTH_LINK_COOKIE, "/api/auth");

        try {
            if (linkToken.isPresent()) {
                UUID userId = jwtService.parseOAuthLinkUserId(linkToken.get());
                AuthResult result = authService.linkGoogleAccount(userId, oidcUser);
                addRefreshCookie(response, result.rawRefreshToken(),
                        Duration.ofDays(appProperties.getJwt().getRefreshTtlDays()));
                response.sendRedirect(frontendUrl + "/settings?google=linked");
                return;
            }

            AuthResult result = authService.authenticateOrRegisterGoogleUser(oidcUser);
            addRefreshCookie(response, result.rawRefreshToken(),
                    Duration.ofDays(appProperties.getJwt().getRefreshTtlDays()));
            response.sendRedirect(frontendUrl + "/oauth/callback");
        } catch (Exception ex) {
            String code = ex.getMessage() != null ? ex.getMessage() : "oauth_failed";
            String encoded = URLEncoder.encode(code, StandardCharsets.UTF_8);
            String target = linkToken.isPresent() ? "/settings?oauthError=" + encoded : "/login?oauthError=" + encoded;
            response.sendRedirect(frontendUrl + target);
        }
    }

    private Optional<String> getCookieValue(HttpServletRequest request, String name) {
        if (request.getCookies() == null) return Optional.empty();
        return Arrays.stream(request.getCookies())
                .filter(c -> name.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank())
                .map(Cookie::getValue)
                .findFirst();
    }

    private void addRefreshCookie(HttpServletResponse response, String value, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from("refresh_token", value)
                .httpOnly(true)
                .secure(appProperties.getCookie().isSecure())
                .path("/api/auth")
                .sameSite("Lax")
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void clearCookie(HttpServletResponse response, String name, String path) {
        ResponseCookie cookie = ResponseCookie.from(name, "")
                .httpOnly(true)
                .secure(appProperties.getCookie().isSecure())
                .path(path)
                .sameSite("Lax")
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
