package com.expensemanager.security;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

@Configuration
@EnableConfigurationProperties(FirebaseProperties.class)
public class FirebaseConfig {
    private static final Logger log = LoggerFactory.getLogger(FirebaseConfig.class);

    @Bean
    public FirebaseApp firebaseApp(FirebaseProperties props) {
        if (!props.isEnabled()) {
            log.info("Firebase authentication is disabled via app.firebase.enabled=false.");
            return null;
        }
        if (!FirebaseApp.getApps().isEmpty()) {
            return FirebaseApp.getApps().get(0);
        }

        try {
            GoogleCredentials credentials = resolveCredentials(props);
            if (credentials == null) {
                log.warn("Firebase Admin SDK credentials not configured. Firebase ID token verification is inactive.");
                return null;
            }

            FirebaseOptions.Builder builder = FirebaseOptions.builder()
                    .setCredentials(credentials);
            if (props.getProjectId() != null && !props.getProjectId().isBlank()) {
                builder.setProjectId(props.getProjectId().trim());
            }

            FirebaseApp app = FirebaseApp.initializeApp(builder.build());
            log.info("Firebase Admin SDK initialized successfully.");
            return app;
        } catch (Exception ex) {
            log.warn("Failed to initialize Firebase Admin SDK: {}", ex.getMessage());
            return null;
        }
    }

    private GoogleCredentials resolveCredentials(FirebaseProperties props) throws IOException {
        if (props.getServiceAccountJson() != null && !props.getServiceAccountJson().isBlank()) {
            try (InputStream is = new ByteArrayInputStream(
                    props.getServiceAccountJson().trim().getBytes(StandardCharsets.UTF_8))) {
                return GoogleCredentials.fromStream(is);
            }
        }
        if (props.getCredentialsPath() != null && !props.getCredentialsPath().isBlank()) {
            Path path = Path.of(props.getCredentialsPath().trim());
            if (Files.exists(path)) {
                try (InputStream is = new FileInputStream(path.toFile())) {
                    return GoogleCredentials.fromStream(is);
                }
            }
            log.warn("Configured Firebase credentials path does not exist: {}", path);
            return null;
        }
        String gac = System.getenv("GOOGLE_APPLICATION_CREDENTIALS");
        if (gac != null && !gac.isBlank() && Files.exists(Path.of(gac))) {
            return GoogleCredentials.getApplicationDefault();
        }
        return null;
    }
}
