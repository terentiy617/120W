package dev.stellarremote.items;

import dev.stellarremote.StellarRemote;
import dev.stellarremote.blocks.AnomalyBlocks;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Rarity;

public final class StellarItems {
    public static final Item REMOTE = new RemoteItem(new Item.Settings().maxCount(1).rarity(Rarity.EPIC));

    private StellarItems() {}

    public static void register() {
        Registry.register(Registries.ITEM, StellarRemote.id("remote"), REMOTE);
        Registry.register(Registries.ITEM_GROUP, StellarRemote.id("creative"),
            FabricItemGroup.builder()
                .displayName(Text.translatable("itemGroup.stellar_remote"))
                .icon(() -> new ItemStack(REMOTE))
                .entries((context, entries) -> {
                    entries.add(REMOTE);
                    AnomalyBlocks.all().forEach(entries::add);
                }).build());
    }
}
