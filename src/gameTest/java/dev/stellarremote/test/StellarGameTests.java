package dev.stellarremote.test;

import dev.stellarremote.StellarRemote;
import dev.stellarremote.blocks.AnomalyBlocks;
import dev.stellarremote.config.ServerConfig;
import dev.stellarremote.events.Sequence;
import dev.stellarremote.items.StellarItems;
import dev.stellarremote.net.SequencePacket;
import dev.stellarremote.world.TerrainJournal;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.UUID;

public final class StellarGameTests implements FabricGameTest {
    @GameTest(templateName = EMPTY_STRUCTURE, batchId = "stellar_content")
    public void registryRecipeAndProtocol(TestContext test) {
        var world = test.getWorld();
        test.assertTrue(world.getRecipeManager().get(StellarRemote.id("remote")).isPresent(), "Remote recipe missing");
        var packet = new SequencePacket(UUID.randomUUID(), UUID.randomUUID(), world.getRegistryKey().getValue(),
            new Vec3d(-241.5, 120.125, 87.5), 91240239, new Sequence(120).impact(), 120, 1.4f);
        var buffer = packet.encode();
        try {
            var decoded = SequencePacket.decode(buffer);
            test.assertTrue(packet.equals(decoded) && decoded.valid(), "Sequence packet did not round-trip");
        } finally {
            buffer.release();
        }
        test.assertFalse(new SequencePacket(packet.id(), packet.initiator(), packet.dimension(),
            packet.origin(), 0, 99_999, 120, 1).valid(), "Invalid age should be rejected");
        test.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE, batchId = "stellar_visual", tickLimit = 255)
    public void visualOnlyAndCooldown(TestContext test) {
        var world = test.getWorld();
        var config = ServerConfig.get();
        test.assertFalse(config.modifyTerrain, "Terrain must default to disabled");
        BlockPos target = test.getAbsolutePos(new BlockPos(1, 7, 1));
        world.setBlockState(target, Blocks.STONE.getDefaultState());
        var player = test.createMockCreativeServerPlayerInWorld();
        player.refreshPositionAndAngles(target.getX() + 0.5, target.getY() + 4, target.getZ() + 0.5, 0, -90);
        player.setStackInHand(Hand.MAIN_HAND, new ItemStack(StellarItems.REMOTE));
        test.assertFalse(StellarItems.REMOTE.use(world, player, Hand.MAIN_HAND).getResult().isAccepted(),
            "Use in open sky should fail");
        player.setPitch(90);
        test.assertTrue(StellarItems.REMOTE.use(world, player, Hand.MAIN_HAND).getResult().isAccepted(),
            "Downward server ray missed the test fixture");
        test.assertTrue(player.getItemCooldownManager().isCoolingDown(StellarItems.REMOTE), "Cooldown was not applied");
        test.assertFalse(StellarItems.REMOTE.use(world, player, Hand.MAIN_HAND).getResult().isAccepted(),
            "Repeated use during cooldown succeeded");
        test.runAtTick(new Sequence(config.cinematicTicks).impact() + 15, () -> {
            test.assertTrue(world.getBlockState(target).isOf(Blocks.STONE), "Visual impact changed terrain");
            player.discard();
            test.complete();
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE, batchId = "stellar_terrain", tickLimit = 255)
    public void terrainPermissionsAndManualRestore(TestContext test) {
        var world = test.getWorld();
        var config = ServerConfig.get();
        config.modifyTerrain = true;
        config.cinematicTicks = 0;
        config.restoreTerrain = false;
        config.craterRadius = 5;
        config.craterDepth = 4;
        BlockPos center = test.getAbsolutePos(new BlockPos(1, 12, 1));
        fixture(test, center);
        var player = test.createMockCreativeServerPlayerInWorld();
        player.refreshPositionAndAngles(center.getX() + 0.5, center.getY() + 4, center.getZ() + 0.5, 0, 90);
        player.setStackInHand(Hand.MAIN_HAND, new ItemStack(StellarItems.REMOTE));
        test.assertFalse(player.hasPermissionLevel(2), "Permission fixture needs a non-operator");
        test.assertTrue(StellarItems.REMOTE.use(world, player, Hand.MAIN_HAND).getResult().isAccepted(),
            "Non-operator should still be able to trigger the visual event");
        var journal = TerrainJournal.get(world);
        test.runAtTick(85, () -> {
            test.assertTrue(world.getBlockState(center).isOf(Blocks.STONE), "Non-operator was able to edit terrain");
            test.assertTrue(journal.start(UUID.randomUUID(), center, 42, config), "Could not queue crater");
            test.assertFalse(journal.start(UUID.randomUUID(), center, 43, config), "Overlapping crater accepted");
        });
        test.runAtTick(112, () -> {
            test.assertTrue(world.getBlockState(center).isAir(), "Crater did not excavate its center");
            test.assertTrue(AnomalyBlocks.all().contains(world.getBlockState(center.down(3)).getBlock()),
                "Crater floor did not receive an anomaly block");
            test.assertTrue(world.getBlockState(center.east(2)).isOf(Blocks.CHEST), "Chest was altered");
            world.setBlockState(center.down(), Blocks.GOLD_BLOCK.getDefaultState());
            test.assertTrue(journal.restoreAll() == 1, "Restore did not queue the crater journal");
        });
        test.runAtTick(141, () -> {
            test.assertTrue(world.getBlockState(center).isOf(Blocks.STONE), "Original stone was not restored");
            test.assertTrue(world.getBlockState(center.down()).isOf(Blocks.GOLD_BLOCK), "Player edit did not survive restore");
            config.modifyTerrain = false;
            config.restoreTerrain = true;
            config.cinematicTicks = 120;
            player.discard();
            test.complete();
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE, batchId = "stellar_auto_restore", tickLimit = 180)
    public void automaticRestore(TestContext test) {
        var world = test.getWorld();
        var config = ServerConfig.get();
        config.modifyTerrain = true;
        config.restoreTerrain = true;
        config.restorationDelaySeconds = 5;
        config.craterRadius = 5;
        config.craterDepth = 4;
        BlockPos center = test.getAbsolutePos(new BlockPos(1, 12, 1));
        fixture(test, center);
        test.assertTrue(TerrainJournal.get(world).start(UUID.randomUUID(), center, 98043, config),
            "Automatic restore fixture could not queue a crater");
        test.runAtTick(24, () -> test.assertTrue(world.getBlockState(center).isAir(), "Crater was not applied"));
        test.runAtTick(151, () -> {
            test.assertTrue(world.getBlockState(center).isOf(Blocks.STONE), "Automatic restore did not run");
            config.modifyTerrain = false;
            test.complete();
        });
    }

    private static void fixture(TestContext test, BlockPos center) {
        var world = test.getWorld();
        for (BlockPos p : BlockPos.iterate(center.add(-7, -5, -7), center.add(7, 0, 7))) {
            world.setBlockState(p, Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS);
        }
        world.setBlockState(center.east(2), Blocks.CHEST.getDefaultState(), Block.NOTIFY_LISTENERS);
    }
}
