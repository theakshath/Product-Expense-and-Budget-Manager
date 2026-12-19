package com.expensemanager.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Component
public class OAuth2AuthenticationFailureHandler implements AuthenticationFailureHandler {
    private final AppProperties appProperties;
    private final HttpCookieOAuth2AuthorizationRequestRepository authRequestRepository;

    public OAuth2AuthenticationFailureHandler(AppProperties appProperties,
                                              HttpCookieOAuth2AuthorizationRequestRepository authRequestRepository) {
        this.appProperties = appProperties;
        this.authRequestRepository = authRequestRepository;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request,
                                        HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        authRequestRepository.removeAuthorizationRequestCookies(response);
        ResponseCookie clearLink = ResponseCookie.from(OAuth2AuthenticationSuccessHandler.OAUTH_LINK_COOKIE, "")
                .httpOnly(true)
                .secure(appProperties.getCookie().isSecure())
                .path("/api/auth")
                .sameSite("Lax")
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, clearLink.toString());

        String code = "oauth_failed";
        if (exception instanceof OAuth2AuthenticationException oauthEx && oauthEx.getError() != null) {
            code = oauthEx.getError().getErrorCode();
        }
        String encoded = URLEncoder.encode(code, StandardCharsets.UTF_8);
        response.sendRedirect(appProperties.getFrontend().getUrl() + "/login?oauthError=" + encoded);
    }
}
