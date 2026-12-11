package dev.stellarremote.config;

import net.minecraft.util.math.MathHelper;

public final class ServerConfig {
    private static ServerConfig current = new ServerConfig();

    public int cooldownSeconds = 30;
    public int targetRange = 96;
    public int observerRange = 192;
    public int cinematicTicks = 120;
    public float effectScale = 1.0f;
    public boolean modifyTerrain = false;
    public boolean restoreTerrain = true;
    public int restorationDelaySeconds = 90;
    public int craterRadius = 16;
    public int craterDepth = 8;
    public int terrainEditsPerTick = 128;

    public static ServerConfig get() {
        return current;
    }

    public static void load() {
        ServerConfig config = JsonConfig.load(JsonConfig.path("server"), ServerConfig.class, ServerConfig::new);
        config.cooldownSeconds = MathHelper.clamp(config.cooldownSeconds, 1, 3600);
        config.targetRange = MathHelper.clamp(config.targetRange, 8, 160);
        config.observerRange = MathHelper.clamp(config.observerRange, config.targetRange, 256);
        config.cinematicTicks = config.cinematicTicks == 0 ? 0 : MathHelper.clamp(config.cinematicTicks, 40, 300);
        config.effectScale = JsonConfig.finite(config.effectScale, 1, 0.4f, 2);
        config.restorationDelaySeconds = MathHelper.clamp(config.restorationDelaySeconds, 5, 86400);
        config.craterRadius = MathHelper.clamp(config.craterRadius, 4, 24);
        config.craterDepth = MathHelper.clamp(config.craterDepth, 2, 14);
        config.terrainEditsPerTick = MathHelper.clamp(config.terrainEditsPerTick, 16, 512);
        current = config;
    }

    public boolean setTerrain(boolean enabled) {
        boolean previous = modifyTerrain;
        modifyTerrain = enabled;
        if (JsonConfig.save(JsonConfig.path("server"), this)) return true;
        modifyTerrain = previous;
        return false;
    }
}
