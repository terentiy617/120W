package dev.stellarremote.client.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.stellarremote.StellarRemote;
import dev.stellarremote.client.cinematic.ClientSequences;
import dev.stellarremote.client.cinematic.ClientSequences.Active;
import dev.stellarremote.client.config.ClientConfig;
import dev.stellarremote.events.Sequence;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

public final class PostEffects {
    private static ShaderProgram shader;
    private static ShaderProgram worldShader;
    private static SimpleFramebuffer emissive;
    private static SimpleFramebuffer scene;
    private static boolean worldDrawn;
    private static boolean irisPresent;
    private static int idleTicks;
    private static final Matrix4f inverseProjection = new Matrix4f();
    private static final Vector4f light = new Vector4f();
    private static float lightRadius;
    private static float centerX;
    private static float centerY;
    private static float shock;
    private static float flash;

    private PostEffects() {}

    public static void register() {
        irisPresent = FabricLoader.getInstance().isModLoaded("iris");
        CoreShaderRegistrationCallback.EVENT.register(context -> {
            context.register(StellarRemote.id("stellar_composite"), VertexFormats.POSITION, ready -> shader = ready);
            context.register(StellarRemote.id("stellar_world"), VertexFormats.POSITION_COLOR, ready -> worldShader = ready);
        });
    }

    static ShaderProgram worldProgram() {
        return worldShader != null ? worldShader : net.minecraft.client.render.GameRenderer.getPositionColorProgram();
    }

    static void resetFrame() {
        worldDrawn = false;
        centerX = 0.5f;
        centerY = 0.5f;
        light.zero();
        shock = 0;
        flash = 0;
    }

    static boolean bindWorld(MinecraftClient client, WorldRenderContext context, Active event, double distance) {
        if (shader == null || irisPresent || !ClientConfig.get().postProcessing) return false;
        Framebuffer main = client.getFramebuffer();
        ensureTargets(main.textureWidth, main.textureHeight);
        emissive.clear(MinecraftClient.IS_SYSTEM_MAC);
        emissive.copyDepthFrom(main);
        emissive.beginWrite(true);
        RenderSystem.colorMask(true, true, true, true);
        worldDrawn = true;
        var offset = event.origin().subtract(context.camera().getPos());
        Vector4f view = new Vector4f((float)offset.x, (float)offset.y + 0.8f, (float)offset.z, 1);
        context.matrixStack().peek().getPositionMatrix().transform(view);
        Matrix4f projection = context.projectionMatrix();
        inverseProjection.set(projection).invert();
        Vector4f clip = projection.transform(new Vector4f(view));
        float a = event.age(context.tickDelta()) - event.sequence.impact();
        float arrival = Sequence.smooth(-5, 3, a);
        float decay = 1 - Sequence.smooth(7, 45, a);
        lightRadius = 19 * event.packet.scale() * ClientConfig.get().effectSize;
        float gain = Math.min(1.35f, ClientConfig.get().glow);
        light.set(view.x, view.y, view.z, arrival * decay * gain);
        if (clip.w > 0) {
            centerX = 0.5f + 0.5f * clip.x / clip.w;
            centerY = 0.5f + 0.5f * clip.y / clip.w;
            boolean onScreen = centerX > -0.5f && centerX < 1.5f && centerY > -0.5f && centerY < 1.5f;
            if (onScreen && a >= 0 && a < 32) {
                float proximity = Math.max(0, 1 - (float)distance / 135);
                shock = (a + 1) / 33f;
                if (ClientConfig.get().brightFlashes) flash = (1 - Sequence.smooth(0, 12, a)) * proximity * 0.24f * gain;
            }
        }
        return true;
    }

    public static void composite(float delta) {
        if (shader == null) return;
        var client = MinecraftClient.getInstance();
        if (client.world == null || ClientSequences.all().isEmpty()) return;
        var config = ClientConfig.get();
        var owner = ClientSequences.owned(client);
        float cosmos = ClientSequences.cinematic(client, owner, delta);
        float t = owner == null ? 0 : owner.age(delta);
        float charge = owner == null ? 0 : Sequence.smooth(0, 32, t)
            * (1 - Sequence.smooth(owner.sequence.beamStart() - 13, owner.sequence.beamStart() + 4, t));
        if (!worldDrawn && charge <= 0.002f && cosmos <= 0.002f) return;
        float progress = owner == null || owner.sequence.cinematicTicks() == 0 ? 0 :
            Math.max(0, Math.min(1, (t - Sequence.CHARGE) / owner.sequence.cinematicTicks()));
        Framebuffer main = client.getFramebuffer();
        if (worldDrawn) {
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scene.fbo);
            GlStateManager._glBlitFrameBuffer(0, 0, main.textureWidth, main.textureHeight,
                0, 0, scene.textureWidth, scene.textureHeight, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
            main.beginWrite(true);
            shader.addSampler("Scene", scene.getColorAttachment());
            shader.addSampler("Emission", emissive.getColorAttachment());
            shader.addSampler("SceneDepth", emissive.getDepthAttachment());
        }
        shader.getUniformOrDefault("Resolution").set((float) main.textureWidth, (float) main.textureHeight);
        shader.getUniformOrDefault("Presentation").set(cosmos, charge,
            Math.min(1.65f, config.glow) * (config.brightFlashes ? 1.0f : 0.58f), worldDrawn ? 1f : 0f);
        shader.getUniformOrDefault("Orbit").set(progress, t / 20f, owner == null ? 0 : (owner.packet.seed() & 1023) / 1024f,
            config.quality.shaderLevel);
        shader.getUniformOrDefault("Eye").set((float)Math.toRadians(client.gameRenderer.getCamera().getYaw()),
            (float)Math.toRadians(client.gameRenderer.getCamera().getPitch()));
        float distortion = config.brightFlashes ? 1 : 0.36f;
        shader.getUniformOrDefault("Impact").set(centerX, centerY, shock * distortion, flash);
        shader.getUniformOrDefault("PointLight").set(light.x, light.y, light.z, light.w);
        shader.getUniformOrDefault("LightRadius").set(lightRadius);
        shader.getUniformOrDefault("InvProjection").set(inverseProjection);

        if (worldDrawn) RenderSystem.disableBlend();
        else {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        }
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(() -> shader);
        var buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION);
        buffer.vertex(-1, -1, 0).next();
        buffer.vertex(1, -1, 0).next();
        buffer.vertex(1, 1, 0).next();
        buffer.vertex(-1, 1, 0).next();
        BufferRenderer.drawWithGlobalProgram(buffer.end());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        RenderSystem.setShader(net.minecraft.client.render.GameRenderer::getPositionColorProgram);
        resetFrame();
    }

    private static void ensureTargets(int width, int height) {
        if (emissive != null && emissive.textureWidth == width && emissive.textureHeight == height) return;
        release();
        emissive = new SimpleFramebuffer(width, height, true, MinecraftClient.IS_SYSTEM_MAC);
        emissive.setClearColor(0, 0, 0, 0);
        scene = new SimpleFramebuffer(width, height, false, MinecraftClient.IS_SYSTEM_MAC);
    }

    public static void evictIdleTargets() {
        if (!ClientSequences.all().isEmpty()) {
            idleTicks = 0;
        } else if (emissive != null && ++idleTicks >= 80) {
            release();
        }
    }

    public static void release() {
        idleTicks = 0;
        WorldGeometry.prune(ClientSequences.all());
        if (emissive != null) {
            emissive.delete();
            emissive = null;
        }
        if (scene != null) {
            scene.delete();
            scene = null;
        }
        resetFrame();
    }
}
