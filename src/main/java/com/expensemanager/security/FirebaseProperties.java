package com.expensemanager.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.firebase")
public class FirebaseProperties {
    private boolean enabled = true;
    private String projectId = "";
    private String credentialsPath = "";
    private String serviceAccountJson = "";
    private boolean checkRevoked = true;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getProjectId() {
        return projectId;
    }

    public void setProjectId(String projectId) {
        this.projectId = projectId;
    }

    public String getCredentialsPath() {
        return credentialsPath;
    }

    public void setCredentialsPath(String credentialsPath) {
        this.credentialsPath = credentialsPath;
    }

    public String getServiceAccountJson() {
        return serviceAccountJson;
    }

    public void setServiceAccountJson(String serviceAccountJson) {
        this.serviceAccountJson = serviceAccountJson;
    }

    public boolean isCheckRevoked() {
        return checkRevoked;
    }

    public void setCheckRevoked(boolean checkRevoked) {
        this.checkRevoked = checkRevoked;
    }
}
