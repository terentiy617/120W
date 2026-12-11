package dev.stellarremote.client;

import dev.stellarremote.client.cinematic.ClientSequences;
import dev.stellarremote.client.config.ClientConfig;
import dev.stellarremote.client.config.StellarOptionsScreen;
import dev.stellarremote.client.render.PostEffects;
import dev.stellarremote.client.render.RemoteRenderer;
import dev.stellarremote.client.render.StellarWorldRenderer;
import dev.stellarremote.net.SequencePacket;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class StellarClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientConfig.load();
        PostEffects.register();
        RemoteRenderer.register();
        KeyBinding settings = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.stellar_remote.settings",
            InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, "itemGroup.stellar_remote"));
        ClientPlayNetworking.registerGlobalReceiver(SequencePacket.CHANNEL, (client, handler, buffer, sender) -> {
            SequencePacket packet = SequencePacket.decode(buffer);
            client.execute(() -> {
                if (client.getNetworkHandler() == handler) ClientSequences.receive(client, packet);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientSequences.clear(client);
            PostEffects.release();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> PostEffects.release());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientSequences.tick(client);
            PostEffects.evictIdleTargets();
            while (settings.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new StellarOptionsScreen(null));
            }
        });
        WorldRenderEvents.LAST.register(StellarWorldRenderer::render);
    }
}
