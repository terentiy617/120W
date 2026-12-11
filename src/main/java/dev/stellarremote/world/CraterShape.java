package dev.stellarremote.world;

import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/** A seed fixes the outline, veins and spires for a particular impact. */
final class CraterShape {
    record Column(int x, int z, int depth, int spire, int material) {}

    static List<Column> columns(BlockPos center, long seed, int radius, int maxDepth) {
        List<Column> result = new ArrayList<>();
        double offset = sample(seed, 0, 0) * Math.PI * 2;
        for (int z = -radius - 3; z <= radius + 3; z++) {
            for (int x = -radius - 3; x <= radius + 3; x++) {
                double angle = Math.atan2(z, x);
                double uneven = 0.94 + Math.sin(angle * 3 + offset) * 0.095
                    + Math.cos(angle * 7 - offset) * 0.065 + (sample(seed, x, z) - 0.5) * 0.09;
                double ratio = Math.hypot(x, z) / (radius * uneven);
                if (ratio >= 1) continue;
                int depth = Math.max(1, (int) Math.round(maxDepth * Math.pow(1 - ratio * ratio, 1.4)));
                double noise = sample(seed ^ 0x4eed4c91L, x, z);
                int spire = ratio > 0.38 && noise > 0.977 ? 2 + (int)(sample(seed, x, z) * 5) : 0;
                double vein = Math.abs(Math.sin(angle * 5 + ratio * 4 + offset + noise * 0.35));
                int material = vein < 0.15 && ratio > 0.22 ? 3 : noise < 0.12 ? 2 : noise > 0.77 ? 1 : 0;
                result.add(new Column(center.getX() + x, center.getZ() + z, depth, spire, material));
            }
        }
        return result;
    }

    private static double sample(long seed, int x, int z) {
        long hash = seed ^ (long) x * 0x9E3779B185EBCA87L ^ (long) z * 0xC2B2AE3D27D4EB4FL;
        hash = (hash ^ (hash >>> 30)) * 0xBF58476D1CE4E5B9L;
        hash = (hash ^ (hash >>> 27)) * 0x94D049BB133111EBL;
        return ((hash ^ (hash >>> 31)) >>> 11) * 0x1.0p-53;
    }
}
