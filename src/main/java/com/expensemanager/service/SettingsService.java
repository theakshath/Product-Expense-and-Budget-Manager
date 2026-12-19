package com.expensemanager.service;

import com.expensemanager.dto.DomainDtos.SettingsRequest;
import com.expensemanager.entity.UserEntity;
import com.expensemanager.entity.UserSettingsEntity;
import com.expensemanager.repository.UserSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Service
public class SettingsService {
    private final UserSettingsRepository settingsRepository;

    public SettingsService(UserSettingsRepository settingsRepository) {
        this.settingsRepository = settingsRepository;
    }

    @Transactional
    public UserSettingsEntity getOrCreate(UserEntity user) {
        return settingsRepository.findById(user.getId())
                .orElseGet(() -> {
                    UserSettingsEntity s = new UserSettingsEntity();
                    s.setUser(user);
                    s.setDisplayName(user.getFullName());
                    return settingsRepository.save(s);
                });
    }

    @Transactional
    public Map<String, Object> getDto(UserEntity user) {
        return toDto(getOrCreate(user));
    }

    @Transactional
    public Map<String, Object> update(UserEntity user, SettingsRequest req) {
        UserSettingsEntity s = getOrCreate(user);
        s.setCurrencyCode(req.currencyCode().trim());
        s.setCurrencySymbol(req.currencySymbol().trim());
        s.setTheme(req.theme().trim());
        s.setDateFormat(req.dateFormat().trim());
        s.setDisplayName(req.userName().trim());
        s = settingsRepository.save(s);
        return toDto(s);
    }

    public static Map<String, Object> toDto(UserSettingsEntity s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("currencyCode", s.getCurrencyCode());
        m.put("currencySymbol", s.getCurrencySymbol());
        m.put("theme", s.getTheme());
        m.put("dateFormat", s.getDateFormat());
        m.put("userName", s.getDisplayName());
        return m;
    }

    public static String formatCurrency(UserSettingsEntity s, double amount) {
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        String sign = amount < 0 ? "-" : "";
        return sign + s.getCurrencySymbol() + " " + nf.format(Math.abs(amount));
    }

    public static String formatDate(UserSettingsEntity s, LocalDate date) {
        if (date == null) return "";
        try {
            return date.format(DateTimeFormatter.ofPattern(s.getDateFormat()));
        } catch (Exception e) {
            return date.toString();
        }
    }
}
