package com.quizplatform.service;

import com.quizplatform.dao.SystemSettingsDAO;
import com.quizplatform.dao.impl.SystemSettingsDAOImpl;
import com.quizplatform.exception.DatabaseException;
import com.quizplatform.model.SystemSetting;
import com.quizplatform.util.ValidationUtil;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Single source of truth for platform configuration
 * (quiz defaults, timer settings, pass percentage, platform branding).
 *
 * Uses a lightweight shared snapshot cache for default DAO lookups so timer
 * ticks, table renders, and navigation do not issue repeated database queries,
 * while invalidating immediately when settings are updated.
 */
public class SystemSettingsService {

    public static final String KEY_DEFAULT_DURATION = "default_duration_minutes";
    public static final String KEY_TIMER_ENABLED = "timer_enabled";
    public static final String KEY_PASS_PERCENTAGE = "pass_percentage";
    public static final String KEY_PLATFORM_NAME = "platform_name";

    public static final int DEFAULT_DURATION_MINUTES = 10;
    public static final boolean DEFAULT_TIMER_ENABLED = true;
    public static final double DEFAULT_PASS_PERCENTAGE = 60.0;
    public static final String DEFAULT_PLATFORM_NAME = "Java-Based Online Quiz Platform";

    private static final long CACHE_TTL_MS = 1_500L;
    private static final Object CACHE_LOCK = new Object();
    private static volatile Map<String, String> cachedSettings;
    private static volatile long cacheLoadedAtMillis;

    private final SystemSettingsDAO settingsDAO;
    private final boolean useSharedCache;

    public SystemSettingsService() {
        this.settingsDAO = new SystemSettingsDAOImpl();
        this.useSharedCache = true;
    }

    public SystemSettingsService(SystemSettingsDAO settingsDAO) {
        this.settingsDAO = settingsDAO;
        this.useSharedCache = false;
    }

    /** Clears the shared settings snapshot so the next read reloads from storage. */
    public static void invalidateCache() {
        synchronized (CACHE_LOCK) {
            cachedSettings = null;
            cacheLoadedAtMillis = 0L;
        }
    }

    private Map<String, String> loadSettingsSnapshot() throws DatabaseException {
        if (!useSharedCache) {
            return readAllIntoMap();
        }
        long now = System.currentTimeMillis();
        Map<String, String> current = cachedSettings;
        if (current != null && (now - cacheLoadedAtMillis) < CACHE_TTL_MS) {
            return current;
        }
        synchronized (CACHE_LOCK) {
            current = cachedSettings;
            now = System.currentTimeMillis();
            if (current != null && (now - cacheLoadedAtMillis) < CACHE_TTL_MS) {
                return current;
            }
            Map<String, String> loaded = readAllIntoMap();
            cachedSettings = loaded;
            cacheLoadedAtMillis = System.currentTimeMillis();
            return loaded;
        }
    }

    private Map<String, String> readAllIntoMap() throws DatabaseException {
        List<SystemSetting> list = settingsDAO.getAllSettings();
        Map<String, String> map = new HashMap<>();
        if (list != null) {
            for (SystemSetting setting : list) {
                if (setting != null && setting.getKey() != null && setting.getValue() != null) {
                    map.put(setting.getKey(), setting.getValue());
                }
            }
        }
        return Collections.unmodifiableMap(map);
    }

    private String readValueSafe(String key, String fallback) {
        try {
            if (!useSharedCache) {
                String value = settingsDAO.getSettingValue(key, fallback);
                return ValidationUtil.isBlank(value) ? fallback : value.trim();
            }
            Map<String, String> snapshot = loadSettingsSnapshot();
            String value = snapshot.get(key);
            if (ValidationUtil.isBlank(value)) {
                return fallback;
            }
            return value.trim();
        } catch (DatabaseException e) {
            return fallback;
        }
    }

    public int getDefaultDurationMinutes() throws DatabaseException {
        String value = settingsDAO.getSettingValue(KEY_DEFAULT_DURATION, String.valueOf(DEFAULT_DURATION_MINUTES));
        return parseDurationOrDefault(value);
    }

    /** Safe default duration lookup that never throws on storage outage or malformed rows. */
    public int getDefaultDurationMinutesOrDefault() {
        return parseDurationOrDefault(readValueSafe(KEY_DEFAULT_DURATION,
                String.valueOf(DEFAULT_DURATION_MINUTES)));
    }

    /** Returns whether the countdown timer is enabled globally (safe fallback: true). */
    public boolean isTimerEnabled() {
        String raw = readValueSafe(KEY_TIMER_ENABLED, String.valueOf(DEFAULT_TIMER_ENABLED));
        if ("false".equalsIgnoreCase(raw)) {
            return false;
        }
        if ("true".equalsIgnoreCase(raw)) {
            return true;
        }
        return DEFAULT_TIMER_ENABLED;
    }

    /** Returns the configured pass threshold percentage (1.0 - 100.0; safe fallback: 60.0). */
    public double getPassPercentage() {
        String raw = readValueSafe(KEY_PASS_PERCENTAGE, String.valueOf(DEFAULT_PASS_PERCENTAGE));
        try {
            double parsed = Double.parseDouble(raw);
            if (!Double.isNaN(parsed) && !Double.isInfinite(parsed) && parsed >= 1.0 && parsed <= 100.0) {
                return parsed;
            }
        } catch (NumberFormatException ignored) {
        }
        return DEFAULT_PASS_PERCENTAGE;
    }

    /** Returns the configured platform branding name (safe fallback: default title). */
    public String getPlatformName() {
        String raw = readValueSafe(KEY_PLATFORM_NAME, DEFAULT_PLATFORM_NAME);
        return ValidationUtil.isBlank(raw) ? DEFAULT_PLATFORM_NAME : raw;
    }

    public String getValue(String key, String defaultValue) throws DatabaseException {
        return settingsDAO.getSettingValue(key, defaultValue);
    }

    public List<SystemSetting> getAllSettings() throws DatabaseException {
        return settingsDAO.getAllSettings();
    }

    /** Used by the admin System Settings panel and AdminServlet with key-specific validation. */
    public void updateSetting(String key, String value) throws DatabaseException {
        if (ValidationUtil.isBlank(key) || ValidationUtil.isBlank(value)) {
            throw new DatabaseException("Setting key and value must not be empty.");
        }
        String normalizedKey = key.trim();
        String normalizedValue = validateAndNormalizeSetting(normalizedKey, value.trim());
        settingsDAO.saveSetting(normalizedKey, normalizedValue);
        if (useSharedCache) {
            invalidateCache();
        }
    }

    private static int parseDurationOrDefault(String value) {
        if (ValidationUtil.isBlank(value)) {
            return DEFAULT_DURATION_MINUTES;
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            return ValidationUtil.isValidDuration(parsed) ? parsed : DEFAULT_DURATION_MINUTES;
        } catch (NumberFormatException e) {
            return DEFAULT_DURATION_MINUTES;
        }
    }

    private static String validateAndNormalizeSetting(String key, String value) throws DatabaseException {
        if (KEY_DEFAULT_DURATION.equals(key)) {
            try {
                int minutes = Integer.parseInt(value);
                if (!ValidationUtil.isValidDuration(minutes)) {
                    throw new DatabaseException("Default duration must be between 1 and 480 minutes.");
                }
                return String.valueOf(minutes);
            } catch (NumberFormatException e) {
                throw new DatabaseException("Default duration must be a whole number (1 - 480).");
            }
        }
        if (KEY_TIMER_ENABLED.equals(key)) {
            if ("true".equalsIgnoreCase(value)) {
                return "true";
            }
            if ("false".equalsIgnoreCase(value)) {
                return "false";
            }
            throw new DatabaseException("timer_enabled must be 'true' or 'false'.");
        }
        if (KEY_PASS_PERCENTAGE.equals(key)) {
            try {
                double pct = Double.parseDouble(value);
                if (Double.isNaN(pct) || Double.isInfinite(pct) || pct < 1.0 || pct > 100.0) {
                    throw new DatabaseException("Pass percentage must be between 1 and 100.");
                }
                return pct == Math.floor(pct) ? String.valueOf((long) pct) : String.valueOf(pct);
            } catch (NumberFormatException e) {
                throw new DatabaseException("Pass percentage must be a numeric value between 1 and 100.");
            }
        }
        if (KEY_PLATFORM_NAME.equals(key)) {
            if (value.length() > 120) {
                throw new DatabaseException("Platform name must not exceed 120 characters.");
            }
            return value;
        }
        return value;
    }

    /** Formats a numeric pass percentage without trailing .0 when whole (e.g. 60% vs 62.5%). */
    public static String formatPercentage(double percentage) {
        if (Math.abs(percentage - Math.rint(percentage)) < 1e-6) {
            return String.valueOf(Math.round(percentage));
        }
        return String.format("%.1f", percentage);
    }
}
