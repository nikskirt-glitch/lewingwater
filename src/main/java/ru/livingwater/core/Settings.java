package ru.livingwater.core;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Все настройки мода одним списком: из него строятся файл конфига, команды и меню. */
public final class Settings {
    public record Option(String key, String page, boolean toggle, int min, int max, int def) {
    }

    private static Option on(String key, String page, boolean def) {
        return new Option(key, page, true, 0, 1, def ? 1 : 0);
    }

    private static Option num(String key, String page, int min, int max, int def) {
        return new Option(key, page, false, min, max, def);
    }

    public static final List<String> PAGES = List.of("water", "lava", "world", "effects", "look");
    public static final List<String> PRESETS = List.of("vanilla", "balanced", "realistic", "performance");

    public static final List<Option> OPTIONS = List.of(
            on("waterRealistic", "water", true),
            num("waterDelay", "water", 1, 20, 3),
            num("waterViscosity", "water", 2, 4, 2),
            on("waterPressure", "water", true),
            num("searchDistance", "water", 4, 48, 16),
            on("evaporation", "water", true),
            on("rainRefill", "water", true),

            on("lavaRealistic", "lava", true),
            num("lavaDelay", "lava", 5, 60, 25),
            num("lavaViscosity", "lava", 2, 6, 3),
            on("lavaPressure", "lava", false),
            on("lavaCooling", "lava", false),

            on("overworld", "world", true),
            on("nether", "world", true),
            on("end", "world", true),
            on("realOceans", "world", true),
            on("infiniteOceans", "world", true),
            on("washAway", "world", true),
            on("displacement", "world", true),
            on("bucketGather", "world", true),
            num("searchNodes", "world", 32, 2048, 256),
            num("maxUpdates", "world", 100, 20000, 2000),

            on("splashes", "effects", true),
            on("sounds", "effects", true),

            num("waterColor", "look", 0, 3, 0),
            on("depthShade", "look", true));

    /** Настройки внешнего вида у каждого игрока свои, остальное решает сервер. */
    public static boolean isClientOnly(Option o) {
        return o.page().equals("look");
    }

    private final Map<String, Integer> values = new LinkedHashMap<>();

    public Settings() {
        reset();
    }

    public void reset() {
        for (Option o : OPTIONS) values.put(o.key(), o.def());
    }

    public static Option find(String key) {
        for (Option o : OPTIONS) if (o.key().equalsIgnoreCase(key)) return o;
        return null;
    }

    public int get(String key) {
        return values.get(key);
    }

    public boolean on(String key) {
        return values.get(key) != 0;
    }

    public void set(String key, int value) {
        Option o = find(key);
        if (o != null) values.put(o.key(), Math.max(o.min(), Math.min(o.max(), value)));
    }

    public Map<String, Integer> values() {
        return values;
    }

    /** Пресет меняет только физику и эффекты, внешний вид не трогает. */
    public boolean preset(String name) {
        if (!PRESETS.contains(name)) return false;
        for (Option o : OPTIONS) if (!isClientOnly(o)) values.put(o.key(), o.def());
        switch (name) {
            case "vanilla" -> {
                set("waterRealistic", 0);
                set("lavaRealistic", 0);
            }
            case "realistic" -> {
                set("waterDelay", 2);
                set("searchDistance", 32);
                set("searchNodes", 768);
                set("maxUpdates", 6000);
                set("lavaPressure", 1);
                set("lavaCooling", 1);
                set("infiniteOceans", 0);
            }
            case "performance" -> {
                set("waterDelay", 5);
                set("searchDistance", 8);
                set("searchNodes", 96);
                set("maxUpdates", 600);
                set("waterPressure", 0);
                set("splashes", 0);
                set("sounds", 0);
            }
            default -> {
            }
        }
        return true;
    }
}
