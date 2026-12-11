package dev.stellarremote.client.render;

import dev.stellarremote.StellarRemote;
import dev.stellarremote.client.cinematic.ClientSequences;
import dev.stellarremote.client.mixin.ItemRendererAccess;
import dev.stellarremote.events.Sequence;
import dev.stellarremote.items.StellarItems;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.ModelIdentifier;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Util;
import net.minecraft.util.math.RotationAxis;

public final class RemoteRenderer {
    private static final ModelIdentifier BODY = model("remote_body");
    private static final ModelIdentifier CORE = model("remote_core");
    private static final ModelIdentifier LIGHTS = model("remote_lights");

    private RemoteRenderer() {}

    public static void register() {
        ModelLoadingPlugin.register(context -> context.addModels(BODY, CORE, LIGHTS));
        BuiltinItemRendererRegistry.INSTANCE.register(StellarItems.REMOTE, RemoteRenderer::render);
    }

    private static ModelIdentifier model(String path) {
        return new ModelIdentifier(StellarRemote.id(path), "inventory");
    }

    private static void render(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices,
                               VertexConsumerProvider consumers, int light, int overlay) {
        MinecraftClient client = MinecraftClient.getInstance();
        var loader = client.getBakedModelManager();
        var renderer = (ItemRendererAccess)client.getItemRenderer();
        var solid = RenderLayers.getItemLayer(stack, true);
        var glow = RenderLayer.getEntityTranslucentEmissive(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
        var owned = mode.isFirstPerson() ? ClientSequences.owned(client) : null;
        float charge = 0;
        if (owned != null) {
            float age = owned.age(client.getTickDelta());
            charge = Sequence.smooth(0, 7, age) * (1 - Sequence.smooth(9, 43, age));
        }

        matrices.push();
        if (charge > 0) {
            matrices.translate(0.5f, 0.5f, 0.5f);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-24 * charge));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(6 * charge));
            matrices.translate(-0.5f, -0.5f - charge * 0.065f, -0.5f);
        }
        renderer.stellarRemote$draw(loader.getModel(BODY), stack, light, overlay, matrices, consumers.getBuffer(solid));
        renderer.stellarRemote$draw(loader.getModel(LIGHTS), stack, LightmapTextureManager.MAX_LIGHT_COORDINATE,
            overlay, matrices, consumers.getBuffer(glow));

        matrices.push();
        matrices.translate(0.5f, 0.67f + charge * 0.115f, 0.5f);
        float spin = (Util.getMeasuringTimeMs() % 5600) * (360f / 5600) + charge * 180;
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(spin));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(15 + charge * 39));
        matrices.translate(-0.5f, -0.67f, -0.5f);
        renderer.stellarRemote$draw(loader.getModel(CORE), stack, LightmapTextureManager.MAX_LIGHT_COORDINATE,
            overlay, matrices, consumers.getBuffer(glow));
        matrices.pop();
        matrices.pop();
    }
}
