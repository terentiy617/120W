package dev.stellarremote.client.render;

import com.mojang.blaze3d.platform.GlStateManager.DstFactor;
import com.mojang.blaze3d.platform.GlStateManager.SrcFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.stellarremote.client.cinematic.ClientSequences;
import dev.stellarremote.client.config.ClientConfig;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

public final class StellarWorldRenderer {
    private record Visible(ClientSequences.Active active, double distance) {}

    private StellarWorldRenderer() {}

    public static void render(WorldRenderContext context) {
        PostEffects.resetFrame();
        WorldGeometry.prune(ClientSequences.all());
        if (ClientSequences.all().isEmpty() || context.matrixStack() == null) return;
        var client = MinecraftClient.getInstance();
        var config = ClientConfig.get();
        Vec3d eye = context.camera().getPos();
        Visible nearest = null;
        List<Visible> visible = new ArrayList<>(6);
        for (var event : ClientSequences.all()) {
            double distance = eye.distanceTo(event.origin());
            if (distance > config.renderDistance) continue;
            Vec3d p = event.origin();
            double extent = 38 * event.packet.scale() * config.effectSize;
            Box bounds = new Box(p.x - extent, p.y - extent * 0.4, p.z - extent,
                p.x + extent, p.y + Math.max(130, extent * 3.2), p.z + extent);
            if (context.frustum() != null && !context.frustum().isVisible(bounds)) continue;
            Visible entry = new Visible(event, distance);
            visible.add(entry);
            if (nearest == null || distance < nearest.distance) nearest = entry;
        }
        if (nearest == null) return;
        var matrix = context.matrixStack().peek().getPositionMatrix();
        boolean offscreen = PostEffects.bindWorld(client, context, nearest.active, nearest.distance);
        var buffer = Tessellator.getInstance().getBuffer();
        var rotation = context.camera().getRotation();
        var right = new org.joml.Vector3f(1, 0, 0).rotate(rotation);
        var up = new org.joml.Vector3f(0, 1, 0).rotate(rotation);
        var mesh = new EffectMesh(buffer, matrix, eye, new Vec3d(right.x, right.y, right.z),
            new Vec3d(up.x, up.y, up.z), config.glow * (config.brightFlashes ? 1f : 0.66f));
        RenderSystem.setShader(PostEffects::worldProgram);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(SrcFactor.SRC_ALPHA, DstFactor.ONE, SrcFactor.ZERO, DstFactor.ONE);
        try {
            buffer.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
            for (Visible entry : visible) {
                WorldGeometry.render(mesh, context.world(), entry.active, context.tickDelta(), entry.distance);
            }
            BufferRenderer.drawWithGlobalProgram(buffer.end());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            if (offscreen) client.getFramebuffer().beginWrite(true);
        }
    }
}
