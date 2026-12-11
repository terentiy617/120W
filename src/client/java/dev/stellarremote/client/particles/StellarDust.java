package dev.stellarremote.client.particles;

import dev.stellarremote.client.render.EffectMesh;
import net.minecraft.util.math.Vec3d;

/** Analytic particles. The seed and frame age replace per-particle game entities. */
public final class StellarDust {
    private StellarDust() {}

    public static void orbit(EffectMesh mesh, Vec3d origin, long seed, int count,
                             double age, double radius, double height, float intensity, boolean outflow) {
        for (int i = 0; i < count; i++) {
            double a = random(seed, i, 0) * 2 * Math.PI;
            double offset = random(seed, i, 1);
            double drift = random(seed, i, 2);
            double life = fract(age * (0.008 + drift * 0.013) + offset);
            double r = radius * (outflow ? 0.1 + life * (0.75 + offset * 0.5) : (0.23 + offset) * (1 - 0.75 * life));
            double theta = a + age * (0.017 + drift * 0.036);
            double y = height * (outflow ? 4 * life * (1 - life) * drift : life * (0.35 + drift * 0.65));
            Vec3d position = origin.add(Math.cos(theta) * r, y, Math.sin(theta) * r);
            float alpha = intensity * (float)Math.sin(life * Math.PI) * (float)(0.38 + offset * 0.62);
            int color = drift > 0.77 ? EffectMesh.WHITE : drift > 0.4 ? EffectMesh.LILAC : EffectMesh.VIOLET;
            mesh.point(position, (0.035 + drift * drift * 0.14) * (1 + height * 0.018), color, alpha, 4);
            if (outflow && i % 11 == 0) {
                Vec3d tail = origin.add(Math.cos(theta - 0.04) * r * 0.91, y * 0.87, Math.sin(theta - 0.04) * r * 0.91);
                mesh.streak(tail, position, 0.028, color, alpha * 0.72f);
            }
        }
    }

    public static double random(long seed, int index, int channel) {
        long value = seed + (index + 1L) * 0x9E3779B97F4A7C15L + (channel + 1L) * 0xD1B54A32D192ED03L;
        value = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
        value = (value ^ value >>> 27) * 0x94D049BB133111EBL;
        return ((value ^ (value >>> 31)) >>> 11) * 0x1.0p-53;
    }

    private static double fract(double value) {
        return value - Math.floor(value);
    }
}
