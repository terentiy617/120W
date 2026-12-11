package dev.stellarremote.commands;

import dev.stellarremote.config.ServerConfig;
import dev.stellarremote.items.StellarItems;
import dev.stellarremote.world.TerrainJournal;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

import static net.minecraft.server.command.CommandManager.literal;

public final class StellarCommands {
    private StellarCommands() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(
            literal("stellarremote")
                .then(literal("give").requires(source -> source.hasPermissionLevel(2)).executes(context -> {
                    var player = context.getSource().getPlayerOrThrow();
                    var stack = new ItemStack(StellarItems.REMOTE);
                    if (!player.getInventory().insertStack(stack)) player.dropItem(stack, false);
                    return 1;
                }))
                .then(literal("terrain").requires(source -> source.hasPermissionLevel(4))
                    .then(literal("on").executes(context -> terrain(context.getSource(), true)))
                    .then(literal("off").executes(context -> terrain(context.getSource(), false))))
                .then(literal("restore").requires(source -> source.hasPermissionLevel(4)).executes(context -> {
                    var source = context.getSource();
                    int count = TerrainJournal.get(source.getWorld()).restoreAll();
                    source.sendFeedback(() -> Text.translatable("stellar_remote.feedback.restoring", count), true);
                    return count;
                }))));
    }

    private static int terrain(ServerCommandSource source, boolean enabled) {
        if (!ServerConfig.get().setTerrain(enabled)) {
            source.sendError(Text.translatable("stellar_remote.feedback.config_error"));
            return 0;
        }
        source.sendFeedback(() -> Text.translatable("stellar_remote.feedback.terrain." + (enabled ? "on" : "off")), true);
        return 1;
    }
}
