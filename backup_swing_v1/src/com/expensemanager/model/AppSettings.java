package com.expensemanager.model;

/**
 * Holds user-configurable application settings.
 */
public class AppSettings {
    private String currencyCode;
    private String currencySymbol;
    private String theme;
    private String dateFormat;
    private String userName;

    public AppSettings() {
        this("INR", "\u20B9", "Light", "yyyy-MM-dd", "User");
    }

    public AppSettings(String currencyCode, String currencySymbol, String theme) {
        this(currencyCode, currencySymbol, theme, "yyyy-MM-dd", "User");
    }

    public AppSettings(String currencyCode, String currencySymbol, String theme,
                       String dateFormat, String userName) {
        this.currencyCode = (currencyCode == null || currencyCode.isBlank()) ? "INR" : currencyCode;
        this.currencySymbol = (currencySymbol == null || currencySymbol.isBlank()) ? "\u20B9" : currencySymbol;
        this.theme = (theme == null || theme.isBlank()) ? "Light" : theme;
        this.dateFormat = (dateFormat == null || dateFormat.isBlank()) ? "yyyy-MM-dd" : dateFormat;
        this.userName = (userName == null || userName.isBlank()) ? "User" : userName.trim();
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode) {
        this.currencyCode = currencyCode;
    }

    public String getCurrencySymbol() {
        return currencySymbol;
    }

    public void setCurrencySymbol(String currencySymbol) {
        this.currencySymbol = currencySymbol;
    }

    public String getTheme() {
        return theme;
    }

    public void setTheme(String theme) {
        this.theme = theme;
    }

    public String getDateFormat() {
        return dateFormat;
    }

    public void setDateFormat(String dateFormat) {
        this.dateFormat = (dateFormat == null || dateFormat.isBlank()) ? "yyyy-MM-dd" : dateFormat;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = (userName == null || userName.isBlank()) ? "User" : userName.trim();
    }
}
