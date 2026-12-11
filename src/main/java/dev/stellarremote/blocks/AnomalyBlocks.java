package dev.stellarremote.blocks;

import dev.stellarremote.StellarRemote;
import net.fabricmc.fabric.api.object.builder.v1.block.FabricBlockSettings;
import net.minecraft.block.AmethystBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

import java.util.List;

public final class AnomalyBlocks {
    private static final FabricBlockSettings BASE = FabricBlockSettings.copyOf(Blocks.AMETHYST_BLOCK);

    public static final Block UMBRAL_STONE = new Block(BASE);
    public static final Block PALE_STONE = new Block(FabricBlockSettings.copyOf(Blocks.CALCITE).luminance(state -> 5));
    public static final Block VIOLET_STONE = new AmethystBlock(FabricBlockSettings.copyOf(Blocks.AMETHYST_BLOCK)
        .luminance(state -> 8));
    public static final Block FRACTURE = new AmethystBlock(FabricBlockSettings.copyOf(Blocks.AMETHYST_BLOCK)
        .luminance(state -> 14));
    public static final Block SPIRE = new SpireBlock(FabricBlockSettings.copyOf(Blocks.AMETHYST_BLOCK).nonOpaque()
        .luminance(state -> 11));

    private AnomalyBlocks() {}

    public static void register() {
        register("umbral_stone", UMBRAL_STONE);
        register("pale_stone", PALE_STONE);
        register("violet_stone", VIOLET_STONE);
        register("fracture", FRACTURE);
        register("spire", SPIRE);
    }

    private static void register(String path, Block block) {
        Registry.register(Registries.BLOCK, StellarRemote.id(path), block);
        Registry.register(Registries.ITEM, StellarRemote.id(path), new BlockItem(block, new Item.Settings()));
    }

    public static List<Block> all() {
        return List.of(UMBRAL_STONE, PALE_STONE, VIOLET_STONE, FRACTURE, SPIRE);
    }
}
