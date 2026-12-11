package dev.stellarremote.client.config;

import dev.stellarremote.config.JsonConfig;

public final class ClientConfig {
    public enum Quality {
        LOW(0.30f, 16, 0), MEDIUM(0.60f, 24, 1), HIGH(1, 36, 2), ULTRA(1.45f, 52, 3);

        public final float density;
        public final int segments;
        public final int shaderLevel;

        Quality(float density, int segments, int shaderLevel) {
            this.density = density;
            this.segments = segments;
            this.shaderLevel = shaderLevel;
        }
    }

    private static ClientConfig current;
    public Quality quality = Quality.HIGH;
    public float glow = 1;
    public float particleDensity = 1;
    public int renderDistance = 192;
    public float effectSize = 1;
    public float volume = 0.75f;
    public boolean cameraShake = true;
    public boolean brightFlashes = true;
    public boolean cinematic = true;
    public boolean postProcessing = true;

    public static void load() {
        current = JsonConfig.load(JsonConfig.path("client"), ClientConfig.class, ClientConfig::new);
        current.sanitize();
    }

    public static ClientConfig get() {
        return current;
    }

    public boolean save() {
        sanitize();
        return JsonConfig.save(JsonConfig.path("client"), this);
    }

    private void sanitize() {
        if (quality == null) quality = Quality.HIGH;
        glow = JsonConfig.finite(glow, 1, 0, 2);
        particleDensity = JsonConfig.finite(particleDensity, 1, 0, 2);
        renderDistance = Math.max(32, Math.min(256, renderDistance));
        effectSize = JsonConfig.finite(effectSize, 1, 0.5f, 1.6f);
        volume = JsonConfig.finite(volume, 0.75f, 0, 1);
    }
}
