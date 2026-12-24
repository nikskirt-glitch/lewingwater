package ru.livingwater;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import ru.livingwater.core.Regions;
import ru.livingwater.core.Settings;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ConfigStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private ConfigStore() {
    }

    private static Path configFile(String name) {
        return FabricLoader.getInstance().getConfigDir().resolve(name);
    }

    public static String toJson(Settings settings) {
        return GSON.toJson(settings.values());
    }

    public static void fromJson(Settings settings, String json) {
        try {
            JsonObject object = JsonParser.parseString(json).getAsJsonObject();
            for (String key : object.keySet()) settings.set(key, object.get(key).getAsInt());
        } catch (RuntimeException e) {
            LivingWater.LOG.warn("Не удалось прочитать настройки", e);
        }
    }

    public static void load(Settings settings, String name) {
        Path file = configFile(name);
        if (!Files.exists(file)) {
            save(settings, name);
            return;
        }
        try {
            fromJson(settings, Files.readString(file));
        } catch (IOException e) {
            LivingWater.LOG.warn("Не удалось открыть {}", file, e);
        }
    }

    public static void save(Settings settings, String name) {
        write(configFile(name), toJson(settings));
    }

    private static Path regionsFile(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("livingwater_regions.json");
    }

    public static Regions loadRegions(MinecraftServer server) {
        Path file = regionsFile(server);
        if (Files.exists(file)) {
            try {
                Regions regions = GSON.fromJson(Files.readString(file), Regions.class);
                if (regions != null) return regions;
            } catch (IOException | RuntimeException e) {
                LivingWater.LOG.warn("Не удалось открыть {}", file, e);
            }
        }
        return new Regions();
    }

    public static void saveRegions(MinecraftServer server, Regions regions) {
        write(regionsFile(server), GSON.toJson(regions));
    }

    private static void write(Path file, String text) {
        try {
            Files.writeString(file, text);
        } catch (IOException e) {
            LivingWater.LOG.warn("Не удалось сохранить {}", file, e);
        }
    }
}
