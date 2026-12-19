package com.expensemanager.security;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class FirebaseAdminTokenVerifier implements FirebaseTokenVerifier {
    private final ObjectProvider<FirebaseApp> firebaseAppProvider;
    private final FirebaseProperties firebaseProperties;

    public FirebaseAdminTokenVerifier(ObjectProvider<FirebaseApp> firebaseAppProvider,
                                      FirebaseProperties firebaseProperties) {
        this.firebaseAppProvider = firebaseAppProvider;
        this.firebaseProperties = firebaseProperties;
    }

    @Override
    public VerifiedFirebaseToken verifyIdToken(String idToken) {
        FirebaseApp firebaseApp = firebaseAppProvider.getIfAvailable();
        if (firebaseApp == null || !firebaseProperties.isEnabled()) {
            return null;
        }
        try {
            FirebaseToken decoded = FirebaseAuth.getInstance(firebaseApp)
                    .verifyIdToken(idToken, firebaseProperties.isCheckRevoked());
            String uid = decoded.getUid();
            if (uid == null || uid.isBlank()) {
                throw new FirebaseTokenInvalidException("Firebase token is missing uid claim.");
            }
            String signInProvider = extractSignInProvider(decoded.getClaims());
            return new VerifiedFirebaseToken(
                    uid,
                    decoded.getEmail(),
                    decoded.isEmailVerified(),
                    decoded.getName(),
                    signInProvider
            );
        } catch (FirebaseAuthException ex) {
            throw new FirebaseTokenInvalidException("Invalid, expired, or revoked Firebase ID token.", ex);
        }
    }

    @SuppressWarnings("unchecked")
    private String extractSignInProvider(Map<String, Object> claims) {
        if (claims == null) return "firebase";
        Object firebaseObj = claims.get("firebase");
        if (firebaseObj instanceof Map<?, ?> firebaseMap) {
            Object provider = firebaseMap.get("sign_in_provider");
            if (provider instanceof String s && !s.isBlank()) {
                return s;
            }
        }
        return "firebase";
    }
}
