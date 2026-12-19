package com.expensemanager.security;

public interface FirebaseTokenVerifier {

    record VerifiedFirebaseToken(
            String uid,
            String email,
            boolean emailVerified,
            String name,
            String signInProvider
    ) {}

    class FirebaseTokenInvalidException extends RuntimeException {
        public FirebaseTokenInvalidException(String message, Throwable cause) {
            super(message, cause);
        }

        public FirebaseTokenInvalidException(String message) {
            super(message);
        }
    }

    /**
     * Verifies a Firebase ID token.
     *
     * @param idToken raw Bearer JWT from Authorization header
     * @return verified token claims, or null if Firebase verification is not configured
     * @throws FirebaseTokenInvalidException if the token is invalid, expired, or revoked
     */
    VerifiedFirebaseToken verifyIdToken(String idToken);
}
