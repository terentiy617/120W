package dev.stellarremote.items;

import dev.stellarremote.config.ServerConfig;
import dev.stellarremote.events.StellarEvents;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

import java.util.List;

public final class RemoteItem extends Item {
    public RemoteItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        if (player.getItemCooldownManager().isCoolingDown(this)) return TypedActionResult.fail(stack);
        if (world.isClient) return TypedActionResult.success(stack);
        if (!(player instanceof ServerPlayerEntity serverPlayer) || !StellarEvents.activate(serverPlayer)) {
            return TypedActionResult.fail(stack);
        }
        player.getItemCooldownManager().set(this, ServerConfig.get().cooldownSeconds * 20);
        return TypedActionResult.consume(stack);
    }

    @Override
    public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.translatable("item.stellar_remote.remote.tooltip").formatted(Formatting.GRAY));
    }
}
