package com.expensemanager.manager;

import com.expensemanager.storage.JsonParseException;
import com.expensemanager.storage.JsonReader;
import com.expensemanager.storage.JsonStorage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Handles JSON data backup and integrity-checked restore operations.
 */
public class BackupManager {
    private static final List<String> DATA_FILES = List.of(
            "transactions.json",
            "budgets.json",
            "categories.json",
            "settings.json",
            "savings_goals.json",
            "recurring_transactions.json",
            "bill_reminders.json"
    );

    private BackupManager() {
    }

    public static Path createBackup(Path targetBaseDir) throws IOException {
        JsonStorage.ensureDataDirectory();
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        Path backupDir = targetBaseDir.resolve("backup_" + stamp);
        Files.createDirectories(backupDir);

        for (String name : DATA_FILES) {
            Path src = JsonStorage.DATA_DIR.resolve(name);
            if (Files.exists(src)) {
                Files.copy(src, backupDir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        return backupDir;
    }

    public static int restoreBackup(Path backupDir) throws IOException, JsonParseException {
        if (backupDir == null || !Files.isDirectory(backupDir)) {
            throw new IOException("Selected backup folder does not exist.");
        }
        // Integrity check: parse every present JSON file before overwriting data/
        int validCount = 0;
        for (String name : DATA_FILES) {
            Path src = backupDir.resolve(name);
            if (Files.exists(src)) {
                String content = Files.readString(src, StandardCharsets.UTF_8).trim();
                if (!content.isEmpty()) {
                    JsonReader.parse(content);
                }
                validCount++;
            }
        }
        if (validCount == 0) {
            throw new IOException("No valid JSON backup files found in the selected folder.");
        }

        JsonStorage.ensureDataDirectory();
        for (String name : DATA_FILES) {
            Path src = backupDir.resolve(name);
            if (Files.exists(src)) {
                Files.copy(src, JsonStorage.DATA_DIR.resolve(name), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        return validCount;
    }
}
