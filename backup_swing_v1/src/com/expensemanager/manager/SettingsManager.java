package com.expensemanager.manager;

import com.expensemanager.model.AppSettings;
import com.expensemanager.storage.JsonStorage;

import java.io.IOException;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Manages application preferences (currency, theme, date format, user name) in settings.json.
 */
public class SettingsManager {
    private static final String FILE_NAME = "settings.json";
    private AppSettings settings;
    private final List<DataChangeListener> listeners = new ArrayList<>();

    public SettingsManager() {
        load();
    }

    public void addListener(DataChangeListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    private void notifyListeners() {
        for (DataChangeListener listener : listeners) {
            listener.onDataChanged();
        }
    }

    public final void load() {
        Map<String, Object> map = JsonStorage.loadObjectMap(FILE_NAME);
        if (map.isEmpty()) {
            settings = new AppSettings();
            save();
        } else {
            String code = JsonStorage.asString(map.get("currencyCode"), "INR");
            String symbol = JsonStorage.asString(map.get("currencySymbol"), "\u20B9");
            String theme = JsonStorage.asString(map.get("theme"), "Light");
            String dateFormat = JsonStorage.asString(map.get("dateFormat"), "yyyy-MM-dd");
            String userName = JsonStorage.asString(map.get("userName"), "User");
            settings = new AppSettings(code, symbol, theme, dateFormat, userName);
        }
    }

    public void save() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("currencyCode", settings.getCurrencyCode());
        map.put("currencySymbol", settings.getCurrencySymbol());
        map.put("theme", settings.getTheme());
        map.put("dateFormat", settings.getDateFormat());
        map.put("userName", settings.getUserName());
        try {
            JsonStorage.saveObjectMap(FILE_NAME, map);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save settings: " + e.getMessage(), e);
        }
    }

    public AppSettings getSettings() {
        return settings;
    }

    public void updateSettings(String currencyCode, String currencySymbol, String theme) {
        updateSettings(currencyCode, currencySymbol, theme, settings.getDateFormat(), settings.getUserName());
    }

    public void updateSettings(String currencyCode, String currencySymbol, String theme,
                               String dateFormat, String userName) {
        settings.setCurrencyCode(currencyCode);
        settings.setCurrencySymbol(currencySymbol);
        settings.setTheme(theme);
        settings.setDateFormat(dateFormat);
        settings.setUserName(userName);
        save();
        notifyListeners();
    }

    public String formatCurrency(double amount) {
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        String sign = amount < 0 ? "-" : "";
        return sign + settings.getCurrencySymbol() + " " + nf.format(Math.abs(amount));
    }

    public String formatDate(LocalDate date) {
        if (date == null) {
            return "";
        }
        try {
            return date.format(DateTimeFormatter.ofPattern(settings.getDateFormat()));
        } catch (Exception e) {
            return date.toString();
        }
    }

    public Path getDataDirectoryPath() {
        return JsonStorage.DATA_DIR.toAbsolutePath();
    }
}
