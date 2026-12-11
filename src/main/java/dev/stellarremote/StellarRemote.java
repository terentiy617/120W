package dev.stellarremote;

import dev.stellarremote.audio.StellarSounds;
import dev.stellarremote.blocks.AnomalyBlocks;
import dev.stellarremote.commands.StellarCommands;
import dev.stellarremote.config.ServerConfig;
import dev.stellarremote.events.StellarEvents;
import dev.stellarremote.items.StellarItems;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class StellarRemote implements ModInitializer {
    public static final String ID = "stellar_remote";
    public static final Logger LOG = LoggerFactory.getLogger(ID);

    public static Identifier id(String path) {
        return new Identifier(ID, path);
    }

    @Override
    public void onInitialize() {
        StellarSounds.register();
        AnomalyBlocks.register();
        StellarItems.register();
        StellarCommands.register();
        ServerLifecycleEvents.SERVER_STARTING.register(server -> ServerConfig.load());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> StellarEvents.clear());
        ServerTickEvents.END_WORLD_TICK.register(StellarEvents::tick);
    }
}
