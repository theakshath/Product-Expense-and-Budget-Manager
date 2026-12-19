package com.expensemanager.security;

import com.expensemanager.entity.UserEntity;
import com.expensemanager.exception.ConflictException;
import com.expensemanager.security.FirebaseTokenVerifier.FirebaseTokenInvalidException;
import com.expensemanager.security.FirebaseTokenVerifier.VerifiedFirebaseToken;
import com.expensemanager.service.FirebaseIdentityService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class FirebaseAuthenticationFilter extends OncePerRequestFilter {
    private final FirebaseTokenVerifier tokenVerifier;
    private final FirebaseIdentityService identityService;
    private final ConcurrentHashMap<String, Object> uidLocks = new ConcurrentHashMap<>();

    public FirebaseAuthenticationFilter(FirebaseTokenVerifier tokenVerifier,
                                        FirebaseIdentityService identityService) {
        this.tokenVerifier = tokenVerifier;
        this.identityService = identityService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = authHeader.substring(7).trim();
            if (!token.isEmpty()) {
                try {
                    VerifiedFirebaseToken verified = tokenVerifier.verifyIdToken(token);
                    if (verified != null) {
                        Object lock = uidLocks.computeIfAbsent(verified.uid(), k -> new Object());
                        UserEntity user;
                        synchronized (lock) {
                            user = identityService.resolveOrProvisionUser(verified);
                        }
                        if (user.isEnabled()) {
                            UserPrincipal principal = new UserPrincipal(user);
                            UsernamePasswordAuthenticationToken authentication =
                                    new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
                            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                            SecurityContextHolder.getContext().setAuthentication(authentication);
                        }
                    }
                } catch (ConflictException conflictEx) {
                    response.setStatus(HttpServletResponse.SC_CONFLICT);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.getWriter().write("{\"error\":\"" + conflictEx.getMessage() + "\"}");
                    return;
                } catch (FirebaseTokenInvalidException ignored) {
                    // May be a legacy HS256 JWT; let JwtAuthenticationFilter attempt verification,
                    // otherwise SecurityConfig authenticationEntryPoint returns 401 Unauthorized.
                }
            }
        }
        filterChain.doFilter(request, response);
    }
}
