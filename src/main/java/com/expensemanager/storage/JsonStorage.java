package com.expensemanager.storage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages local JSON storage files inside the data/ directory.
 * Safely handles missing, empty, or corrupted JSON files.
 */
public class JsonStorage<T> implements DataStorage<T> {
    public static final Path DATA_DIR = resolveDataDir();

    private static Path resolveDataDir() {
        String prop = System.getProperty("expense.data.dir");
        if (prop != null && !prop.isBlank()) {
            return Paths.get(prop);
        }
        String env = System.getenv("EXPENSE_DATA_DIR");
        if (env != null && !env.isBlank()) {
            return Paths.get(env);
        }
        return Paths.get("data");
    }

    private final Path filePath;
    private final T defaultValue;

    public JsonStorage(String fileName, T defaultValue) {
        this.filePath = DATA_DIR.resolve(fileName);
        this.defaultValue = defaultValue;
    }

    public static void ensureDataDirectory() throws IOException {
        if (!Files.exists(DATA_DIR)) {
            Files.createDirectories(DATA_DIR);
        }
    }

    @Override
    public Path getFilePath() {
        return filePath;
    }

    @Override
    @SuppressWarnings("unchecked")
    public T load() throws IOException {
        ensureDataDirectory();
        if (!Files.exists(filePath)) {
            save(defaultValue);
            return defaultValue;
        }
        String content = Files.readString(filePath, StandardCharsets.UTF_8).trim();
        if (content.startsWith("\uFEFF")) {
            content = content.substring(1).trim();
        }
        if (content.isEmpty()) {
            save(defaultValue);
            return defaultValue;
        }
        try {
            Object parsed = JsonReader.parse(content);
            return (T) parsed;
        } catch (JsonParseException | ClassCastException e) {
            Path backup = Paths.get(filePath.toString() + ".corrupt.bak");
            try {
                Files.copy(filePath, backup, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
            }
            save(defaultValue);
            return defaultValue;
        }
    }

    @Override
    public void save(T data) throws IOException {
        ensureDataDirectory();
        JsonWriter.writeToFile(filePath, data);
    }

    public static List<Map<String, Object>> loadObjectList(String fileName) {
        JsonStorage<List<Object>> storage = new JsonStorage<>(fileName, new ArrayList<>());
        try {
            Object loaded = storage.load();
            if (!(loaded instanceof List<?> rawList)) {
                return new ArrayList<>();
            }
            List<Map<String, Object>> result = new ArrayList<>();
            for (Object item : rawList) {
                if (item instanceof Map<?, ?> rawMap) {
                    Map<String, Object> typedMap = new LinkedHashMap<>();
                    for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                        typedMap.put(String.valueOf(entry.getKey()), entry.getValue());
                    }
                    result.add(typedMap);
                }
            }
            return result;
        } catch (IOException e) {
            return new ArrayList<>();
        }
    }

    public static void saveObjectList(String fileName, List<Map<String, Object>> items) throws IOException {
        JsonStorage<List<Map<String, Object>>> storage = new JsonStorage<>(fileName, new ArrayList<>());
        storage.save(items);
    }

    public static Map<String, Object> loadObjectMap(String fileName) {
        JsonStorage<Map<String, Object>> storage = new JsonStorage<>(fileName, new LinkedHashMap<>());
        try {
            Object loaded = storage.load();
            if (!(loaded instanceof Map<?, ?> rawMap)) {
                return new LinkedHashMap<>();
            }
            Map<String, Object> result = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                result.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            return result;
        } catch (IOException e) {
            return new LinkedHashMap<>();
        }
    }

    public static void saveObjectMap(String fileName, Map<String, Object> map) throws IOException {
        JsonStorage<Map<String, Object>> storage = new JsonStorage<>(fileName, new LinkedHashMap<>());
        storage.save(map);
    }

    public static String asString(Object obj, String fallback) {
        return obj == null ? fallback : String.valueOf(obj);
    }

    public static double asDouble(Object obj, double fallback) {
        if (obj instanceof Number num) {
            return num.doubleValue();
        }
        if (obj != null) {
            try {
                return Double.parseDouble(obj.toString());
            } catch (NumberFormatException ignored) {
            }
        }
        return fallback;
    }

    public static boolean asBoolean(Object obj, boolean fallback) {
        if (obj instanceof Boolean bool) {
            return bool;
        }
        if (obj != null) {
            return Boolean.parseBoolean(obj.toString());
        }
        return fallback;
    }
}
