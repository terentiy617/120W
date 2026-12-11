package dev.stellarremote.client.render;

import dev.stellarremote.client.cinematic.ClientSequences.Active;
import dev.stellarremote.client.config.ClientConfig;
import dev.stellarremote.client.particles.StellarDust;
import dev.stellarremote.events.Sequence;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import static dev.stellarremote.client.render.EffectMesh.*;

final class WorldGeometry {
    // Relative positions of the signature seven-star constellation.
    private static final double[][] STARS = {
        {-12, -4, -7}, {-7, 2, -2}, {0, 0, 1}, {6, 5, -4}, {12, -3, 4}, {7, -6, 9}, {-4, -7, 9}
    };
    private static final int[][] LINKS = {{0, 1}, {1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 2}, {2, 6}, {6, 0}};

    private record Surface(int frame, double scale, Vec3d[][] trails) {}
    private static final Map<Active, Surface> SURFACES = new HashMap<>();

    private WorldGeometry() {}

    static void prune(Collection<Active> active) {
        SURFACES.keySet().retainAll(active);
    }

    static void render(EffectMesh mesh, ClientWorld world, Active active, float delta, double distance) {
        ClientConfig config = ClientConfig.get();
        double lod = distance < 45 ? 1 : distance < 100 ? 0.63 : 0.32;
        int segments = Math.max(12, (int)(config.quality.segments * lod));
        int dust = (int)(330 * config.particleDensity * config.quality.density * lod);
        float age = active.age(delta);
        float beamAge = age - active.sequence.beamStart();
        double s = active.packet.scale() * config.effectSize;
        double height = Math.min(112 * s, Math.max(32, world.getTopY() + 16 - active.origin().y));
        long seed = active.packet.seed();
        Vec3d origin = active.origin();
        float flash = config.brightFlashes ? 1 : 0.38f;

        if (beamAge < 0) {
            float rise = Sequence.smooth(0, 43, age);
            float focus = 0.8f * rise + 0.2f * Sequence.smooth(active.sequence.beamStart() - 13, active.sequence.beamStart(), age);
            Vec3d star = origin.add(0, Math.min(height - 5, 36 * s), 0);
            mesh.flare(star, (0.75 + focus * 2.95) * s, LILAC, focus * 0.85f, 16);
            constellation(mesh, star, s, age, focus);
            ring(mesh, star, 5.2 * s, 0.2 * s, 0.4, age * 0.034, 0.08, segments, VIOLET, focus * 0.4f);
            ring(mesh, star, 7.4 * s, 0.26 * s, -0.5, -age * 0.024, -0.09, segments, LILAC, focus * 0.34f);
            StellarDust.orbit(mesh, origin, seed, dust, age, 11 * s, 28 * s, focus * 0.87f, false);
            return;
        }

        if (beamAge < Sequence.BEAM) {
            float strength = Sequence.smooth(0, 8, beamAge) * (1 - Sequence.smooth(41, Sequence.BEAM, beamAge));
            float strike = Sequence.smooth(1, Sequence.IMPACT_OFFSET, beamAge);
            double base = height * (1 - strike);
            Vec3d beam = origin.add(0, base, 0);
            double beamLength = height - base + 0.1;
            shell(mesh, beam, beamLength, 4.7 * s, segments, age, INDIGO, strength * 0.085f);
            shell(mesh, beam, beamLength, 2.25 * s, segments, -age, VIOLET, strength * 0.25f);
            shell(mesh, beam, beamLength, 0.78 * s, segments, age, LILAC, strength * 0.65f);
            shell(mesh, beam, beamLength, 0.34 * s, segments, -age, WHITE, strength * 0.92f);
            for (int i = 0; i < 4; i++) {
                double offset = ((beamAge * (0.021 + i * 0.002) + i * 0.26) % 1) * beamLength;
                ring(mesh, beam.add(0, offset, 0), (3.4 + i * 0.75) * s, 0.3 * s, 0.18 * i - 0.24,
                    beamAge * (0.11 + 0.022 * i), 0.07, segments, i % 2 == 0 ? LILAC : VIOLET, strength * 0.65f);
            }
            for (int i = 0; i < (distance < 80 ? 5 : 2); i++) {
                ribbon(mesh, beam, beamLength, s, age, i, segments, strength);
            }
            for (int i = 0; i < (distance < 90 ? 5 : 2); i++) {
                double y = beamLength * (0.12 + StellarDust.random(seed, i, 1) * 0.68);
                double angle = i * 2.4 + age * 0.105;
                Vec3d a = beam.add(0, y, 0);
                Vec3d b = beam.add(Math.cos(angle) * 5.7 * s, y + 3.8 * s, Math.sin(angle) * 5.7 * s);
                arc(mesh, a, b, seed + i * 41L, (int)(age / 2), 0.65 * s, strength * flash * 0.74f);
            }
            float contact = Sequence.smooth(7, 17, beamAge);
            mesh.flare(beam, (2.1 + 3.8 * contact) * s, LILAC, strength * (0.48f + 0.52f * flash), 18);
            if (contact > 0) {
                StellarDust.orbit(mesh, origin, seed, dust, beamAge, 23 * s, 14 * s, strength * contact, true);
            }
        }

        float after = beamAge - Sequence.IMPACT_OFFSET;
        if (after >= 0) {
            float decay = 1 - Sequence.smooth(14, Sequence.BEAM + Sequence.RESIDUAL - Sequence.IMPACT_OFFSET, after);
            for (int i = 0; i < 3; i++) {
                float wave = (after - 7 * i) / (33f + i * 9f);
                if (wave < 0 || wave >= 1) continue;
                ring(mesh, origin.add(0, 0.28 + i * 0.16, 0), (1 + wave * 28) * s, (0.2 + wave * 0.7) * s, 0,
                    age * 0.035, 0.018, segments * 2, i == 0 ? WHITE : VIOLET,
                    (1 - wave) * (0.32f + flash * 0.32f));
            }
            fracture(mesh, world, active, age, s, decay, distance < 95 ? 9 : 4);
            StellarDust.orbit(mesh, origin, seed ^ 55, dust / 3, age, 13 * s, 4.5 * s, decay * 0.52f, true);
        }
    }

    private static void constellation(EffectMesh mesh, Vec3d center, double s, float age, float visible) {
        Vec3d[] stars = new Vec3d[STARS.length];
        double rotation = age * 0.008;
        for (int i = 0; i < STARS.length; i++) {
            double[] p = STARS[i];
            stars[i] = center.add((p[0] * Math.cos(rotation) - p[2] * Math.sin(rotation)) * s,
                p[1] * s, (p[0] * Math.sin(rotation) + p[2] * Math.cos(rotation)) * s);
            float alpha = visible * Sequence.smooth(5 + i * 3, 20 + i * 3, age);
            mesh.flare(stars[i], (0.42 + 0.13 * Math.sin(age * 0.21 + i)) * s, LILAC, alpha, 8);
        }
        for (int i = 0; i < LINKS.length; i++) {
            Vec3d from = stars[LINKS[i][0]];
            Vec3d to = stars[LINKS[i][1]];
            float progress = Sequence.smooth(14 + i * 2, 31 + i * 2, age);
            if (progress <= 0) continue;
            mesh.streak(from, from.lerp(to, progress), 0.045 * s, LILAC, visible * progress * 0.52f);
        }
    }

    private static void shell(EffectMesh mesh, Vec3d origin, double height, double radius, int sides,
                              float time, int color, float opacity) {
        for (int band = 0; band < 7; band++) {
            double f = band / 7.0;
            double g = (band + 1) / 7.0;
            double r0 = radius * (0.83 + 0.17 * Math.cos(f * 9 + time * 0.12) + 0.17 * (1 - f));
            double r1 = radius * (0.83 + 0.17 * Math.cos(g * 9 + time * 0.12) + 0.17 * (1 - g));
            for (int i = 0; i < sides; i++) {
                double a = 2 * Math.PI * i / sides + time * 0.031;
                double b = a + 2 * Math.PI / sides;
                float alpha = opacity * (float)(0.65 + 0.25 * Math.sin(a * 5 + f * 23 + time * 0.22));
                mesh.gradientQuad(polar(origin, a, r0, height * f), polar(origin, b, r0, height * f),
                    polar(origin, b + 0.35, r1, height * g), polar(origin, a + 0.35, r1, height * g),
                    color, alpha * (1 - (float)f * 0.63f), alpha * (1 - (float)g * 0.72f));
            }
        }
    }

    private static void ring(EffectMesh mesh, Vec3d center, double radius, double width, double tilt, double phase,
                             double ripple, int sides, int color, float opacity) {
        for (int i = 0; i < sides; i++) {
            double a = 2 * Math.PI * i / sides;
            double b = 2 * Math.PI * (i + 1) / sides;
            float alpha = opacity * (float)(0.18 + 0.82 * Math.pow(0.5 + 0.5 * Math.cos(a * 3 + phase * 4), 2));
            Vec3d a0 = ringPoint(center, a, radius, tilt, phase, ripple);
            Vec3d b0 = ringPoint(center, b, radius, tilt, phase, ripple);
            mesh.gradientQuad(a0, b0, ringPoint(center, b, radius + width, tilt, phase, ripple),
                ringPoint(center, a, radius + width, tilt, phase, ripple), color, alpha, 0);
            mesh.gradientQuad(a0, b0, ringPoint(center, b, radius - width, tilt, phase, ripple),
                ringPoint(center, a, radius - width, tilt, phase, ripple), color, alpha, 0);
        }
    }

    private static Vec3d ringPoint(Vec3d center, double angle, double radius, double tilt, double phase, double ripple) {
        return polar(center, angle + phase, radius,
            radius * (Math.sin(angle) * tilt + Math.sin(angle * 7 + phase * 3) * ripple));
    }

    private static Vec3d polar(Vec3d center, double angle, double radius, double y) {
        return center.add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
    }

    private static void ribbon(EffectMesh mesh, Vec3d beam, double height, double scale, float age,
                               int index, int segments, float strength) {
        for (int i = 0; i < segments; i++) {
            double f = (double)i / segments;
            double g = (double)(i + 1) / segments;
            double phase = index * 2.4 + age * (index % 2 == 0 ? -0.12 : 0.11);
            double a = phase + f * (13 + index);
            double b = phase + g * (13 + index);
            double radius = (2.0 + index * 0.26) * scale;
            double width = (0.14 + 0.22 * Math.sin(f * Math.PI)) * scale;
            float alpha = strength * (float)(0.22 + 0.5 * (1 - f));
            mesh.gradientQuad(polar(beam, a, radius, f * height), polar(beam, b, radius, g * height),
                polar(beam, b + 0.36, radius + width, g * height + 0.5),
                polar(beam, a + 0.36, radius + width, f * height + 0.5),
                index % 2 == 0 ? LILAC : VIOLET, alpha, 0);
        }
    }

    private static void arc(EffectMesh mesh, Vec3d from, Vec3d to, long seed, int frame, double jitter, float alpha) {
        Vec3d previous = from;
        for (int i = 1; i <= 8; i++) {
            Vec3d next = from.lerp(to, i / 8.0);
            if (i < 8) {
                int cell = frame * 11 + i;
                next = next.add((StellarDust.random(seed, cell, 0) - 0.5) * jitter,
                    (StellarDust.random(seed, cell, 1) - 0.5) * jitter,
                    (StellarDust.random(seed, cell, 2) - 0.5) * jitter);
            }
            mesh.streak(previous, next, 0.076, VIOLET, alpha * 0.47f);
            mesh.streak(previous, next, 0.027, WHITE, alpha);
            previous = next;
        }
    }

    private static void fracture(EffectMesh mesh, ClientWorld world, Active active,
                                 float age, double scale, float strength, int veins) {
        long seed = active.packet.seed();
        int frame = (int)age / 9;
        Surface surface = SURFACES.get(active);
        if (surface == null || surface.frame != frame || surface.scale != scale) {
            surface = traceSurface(world, active.origin(), seed, frame, scale);
            SURFACES.put(active, surface);
        }
        for (int i = 0; i < veins; i++) {
            double angle = StellarDust.random(seed, i, 0) * 2 * Math.PI;
            Vec3d[] trail = surface.trails[i];
            for (int j = 1; j < trail.length; j++) {
                Vec3d next = trail[j];
                float pulse = strength * (float)(0.44 + 0.26 * Math.sin(age * 0.21 + j - i));
                mesh.streak(trail[j - 1], next, 0.14 * scale, VIOLET, pulse * 0.48f);
                mesh.streak(trail[j - 1], next, 0.036 * scale, LILAC, pulse);
                if (j % 4 == 0 && (i + (int)(age / 7)) % 3 == 0) {
                    arc(mesh, next, next.add(Math.cos(angle) * scale, 1.4 * scale, Math.sin(angle) * scale),
                        seed + i, (int)(age / 3), scale * 0.55, pulse);
                }
            }
            crystal(mesh, trail[trail.length - 1], scale * (0.72 + StellarDust.random(seed, i, 3)),
                angle, strength * 0.42f);
        }
    }

    private static Surface traceSurface(ClientWorld world, Vec3d origin, long seed, int frame, double scale) {
        Vec3d[][] trails = new Vec3d[9][9];
        for (int i = 0; i < trails.length; i++) {
            double angle = StellarDust.random(seed, i, 0) * 2 * Math.PI;
            double length = (5 + StellarDust.random(seed, i, 1) * 12) * scale;
            trails[i][0] = ground(world, polar(origin, angle, scale * 1.25, 0), origin.y, scale);
            for (int j = 1; j < trails[i].length; j++) {
                double bend = (StellarDust.random(seed, i * 17 + j, 2) - 0.5) * 0.49;
                trails[i][j] = ground(world, polar(origin, angle + bend, length * (j + 1) / 9, 0), origin.y, scale);
            }
        }
        return new Surface(frame, scale, trails);
    }

    private static Vec3d ground(ClientWorld world, Vec3d sample, double baseY, double scale) {
        int base = (int)Math.floor(baseY);
        BlockPos.Mutable pos = new BlockPos.Mutable((int)Math.floor(sample.x), base, (int)Math.floor(sample.z));
        if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) return sample;
        int from = Math.min(world.getTopY() - 2, base + 3);
        int to = Math.max(world.getBottomY(), base - Math.max(10, (int)(6 * scale)));
        for (int y = from; y >= to; y--) {
            pos.setY(y);
            if (!world.getBlockState(pos).isSolidBlock(world, pos)) continue;
            pos.setY(y + 1);
            if (world.getBlockState(pos).isAir()) return new Vec3d(sample.x, y + 1.035, sample.z);
        }
        return sample.add(0, 0.03, 0);
    }

    private static void crystal(EffectMesh mesh, Vec3d ground, double scale, double phase, float alpha) {
        Vec3d tip = ground.add(Math.cos(phase) * scale * 0.22, 2.45 * scale, Math.sin(phase) * scale * 0.22);
        for (int i = 0; i < 5; i++) {
            double a = phase + i * Math.PI * 0.4;
            double b = a + Math.PI * 0.4;
            Vec3d p = polar(ground, a, scale * 0.29, scale * 0.75);
            Vec3d q = polar(ground, b, scale * 0.29, scale * 0.75);
            mesh.triangle(p, q, tip, i % 2 == 0 ? VIOLET : INDIGO, alpha * 0.42f);
            mesh.streak(p, tip, scale * 0.025, LILAC, alpha);
            mesh.streak(p, ground, scale * 0.035, VIOLET, alpha * 0.8f);
        }
    }
}
