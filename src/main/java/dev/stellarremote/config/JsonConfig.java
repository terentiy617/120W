package dev.stellarremote.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.stellarremote.StellarRemote;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Supplier;

public final class JsonConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private JsonConfig() {}

    public static Path path(String side) {
        return FabricLoader.getInstance().getConfigDir().resolve("stellar-remote-" + side + ".json");
    }

    public static <T> T load(Path path, Class<T> type, Supplier<T> defaults) {
        if (Files.notExists(path)) {
            T value = defaults.get();
            save(path, value);
            return value;
        }
        try (var reader = Files.newBufferedReader(path)) {
            T value = GSON.fromJson(reader, type);
            return value == null ? defaults.get() : value;
        } catch (IOException | JsonParseException e) {
            StellarRemote.LOG.warn("Could not read {}. Using defaults.", path.getFileName(), e);
            return defaults.get();
        }
    }

    public static boolean save(Path path, Object value) {
        Path temp = null;
        try {
            Files.createDirectories(path.getParent());
            temp = Files.createTempFile(path.getParent(), "stellar-remote-", ".tmp");
            Files.writeString(temp, GSON.toJson(value) + System.lineSeparator());
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            StellarRemote.LOG.error("Could not save {}", path.getFileName(), e);
            return false;
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException e) {
                    StellarRemote.LOG.warn("Could not remove temporary configuration {}", temp, e);
                }
            }
        }
    }

    public static float finite(float value, float fallback, float low, float high) {
        return Float.isFinite(value) ? Math.max(low, Math.min(high, value)) : fallback;
    }
}
