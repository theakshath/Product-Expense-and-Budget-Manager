package com.expensemanager.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private final Jwt jwt = new Jwt();
    private final Cors cors = new Cors();
    private final Frontend frontend = new Frontend();
    private final Cookie cookie = new Cookie();

    public Jwt getJwt() { return jwt; }
    public Cors getCors() { return cors; }
    public Frontend getFrontend() { return frontend; }
    public Cookie getCookie() { return cookie; }

    public static class Jwt {
        private String secret;
        private long accessTtlMinutes = 15;
        private long refreshTtlDays = 7;
        private long resetTtlMinutes = 30;

        public String getSecret() { return secret; }
        public void setSecret(String secret) { this.secret = secret; }
        public long getAccessTtlMinutes() { return accessTtlMinutes; }
        public void setAccessTtlMinutes(long accessTtlMinutes) { this.accessTtlMinutes = accessTtlMinutes; }
        public long getRefreshTtlDays() { return refreshTtlDays; }
        public void setRefreshTtlDays(long refreshTtlDays) { this.refreshTtlDays = refreshTtlDays; }
        public long getResetTtlMinutes() { return resetTtlMinutes; }
        public void setResetTtlMinutes(long resetTtlMinutes) { this.resetTtlMinutes = resetTtlMinutes; }
    }

    public static class Cors {
        private List<String> allowedOrigins = List.of("http://localhost:5173");

        public List<String> getAllowedOrigins() { return allowedOrigins; }
        public void setAllowedOrigins(List<String> allowedOrigins) { this.allowedOrigins = allowedOrigins; }
    }

    public static class Frontend {
        private String url = "http://localhost:5173";

        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
    }

    public static class Cookie {
        private boolean secure = false;

        public boolean isSecure() { return secure; }
        public void setSecure(boolean secure) { this.secure = secure; }
    }
}
