package dev.stellarremote.client.render;

import net.minecraft.client.render.BufferBuilder;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** All world glow geometry is submitted in one position/color batch. */
public final class EffectMesh {
    public static final Vec3d UP = new Vec3d(0, 1, 0);
    public static final int WHITE = 0xfff3ff;
    public static final int LILAC = 0xcda6ff;
    public static final int VIOLET = 0x9652ff;
    public static final int INDIGO = 0x6249ff;

    private final BufferBuilder out;
    private final Matrix4f matrix;
    private final Vec3d camera;
    private final Vec3d right;
    private final Vec3d up;
    private final float gain;

    EffectMesh(BufferBuilder out, Matrix4f matrix, Vec3d camera, Vec3d right, Vec3d up, float gain) {
        this.out = out;
        this.matrix = matrix;
        this.camera = camera;
        this.right = right;
        this.up = up;
        this.gain = gain;
    }

    public Vec3d camera() { return camera; }

    public void point(Vec3d position, double radius, int color, float alpha, int sides) {
        Vec3d previous = position.add(right.multiply(radius));
        for (int i = 1; i <= sides; i++) {
            double theta = 2 * Math.PI * i / sides;
            Vec3d next = position.add(right.multiply(Math.cos(theta) * radius)).add(up.multiply(Math.sin(theta) * radius));
            vertex(position, color, alpha);
            vertex(previous, color, 0);
            vertex(next, color, 0);
            previous = next;
        }
    }

    public void flare(Vec3d pos, double radius, int color, float alpha, int sides) {
        point(pos, radius * 2.4, VIOLET, alpha * 0.21f, sides);
        point(pos, radius, color, alpha * 0.65f, sides);
        point(pos, radius * 0.27, WHITE, alpha, sides);
        streak(pos.subtract(right.multiply(radius * 1.65)), pos.add(right.multiply(radius * 1.65)),
            radius * 0.085, LILAC, alpha * 0.42f);
        streak(pos.subtract(up.multiply(radius * 1.1)), pos.add(up.multiply(radius * 1.1)),
            radius * 0.065, LILAC, alpha * 0.55f);
    }

    public void streak(Vec3d a, Vec3d b, double width, int color, float alpha) {
        Vec3d side = b.subtract(a).crossProduct(camera.subtract(a)).normalize().multiply(width);
        if (side.lengthSquared() < 1e-10) side = right.multiply(width);
        gradientQuad(a.subtract(side), a.add(side), b.add(side), b.subtract(side), color, alpha, alpha);
    }

    public void gradientQuad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color, float near, float far) {
        vertex(a, color, near);
        vertex(b, color, near);
        vertex(c, color, far);
        vertex(a, color, near);
        vertex(c, color, far);
        vertex(d, color, far);
    }

    public void triangle(Vec3d a, Vec3d b, Vec3d c, int color, float alpha) {
        vertex(a, color, alpha);
        vertex(b, color, alpha);
        vertex(c, color, alpha);
    }

    private void vertex(Vec3d pos, int color, float alpha) {
        Vec3d relative = pos.subtract(camera);
        out.vertex(matrix, (float)relative.x, (float)relative.y, (float)relative.z)
            .color(color >> 16 & 255, color >> 8 & 255, color & 255, (int)(255 * Math.min(1, alpha * gain))).next();
    }
}
