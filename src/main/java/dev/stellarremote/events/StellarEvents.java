package dev.stellarremote.events;

import dev.stellarremote.config.ServerConfig;
import dev.stellarremote.net.SequencePacket;
import dev.stellarremote.world.TerrainJournal;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class StellarEvents {
    private static final int MAX_ACTIVE_IN_WORLD = 6;
    private static final int MAX_ACTIVE_IN_SERVER = 18;
    private static final Map<ServerWorld, List<Event>> ACTIVE = new HashMap<>();

    private record Event(UUID id, UUID initiator, Vec3d origin, BlockPos target, long seed,
                         long started, Sequence sequence, float scale, boolean terrain) {}

    private StellarEvents() {}

    public static boolean activate(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        ServerConfig config = ServerConfig.get();
        HitResult hit = player.raycast(config.targetRange, 1, false);
        if (hit.getType() != HitResult.Type.BLOCK || !world.getWorldBorder().contains(BlockPos.ofFloored(hit.getPos()))) {
            player.sendMessage(Text.translatable("stellar_remote.feedback.no_target"), true);
            return false;
        }
        var events = ACTIVE.computeIfAbsent(world, ignored -> new ArrayList<>());
        if (events.size() >= MAX_ACTIVE_IN_WORLD
            || ACTIVE.values().stream().mapToInt(List::size).sum() >= MAX_ACTIVE_IN_SERVER
            || events.stream().anyMatch(event -> event.initiator.equals(player.getUuid()))) {
            player.sendMessage(Text.translatable("stellar_remote.feedback.busy"), true);
            return false;
        }
        BlockPos target = ((net.minecraft.util.hit.BlockHitResult) hit).getBlockPos();
        boolean terrain = config.modifyTerrain && player.hasPermissionLevel(2);
        Vec3d origin = Vec3d.ofCenter(target).add(0, 0.49, 0);
        Event event = new Event(UUID.randomUUID(), player.getUuid(), origin, target, world.getRandom().nextLong(),
            world.getTime(), new Sequence(config.cinematicTicks), config.effectScale, terrain);
        events.add(event);
        send(world, event, 0, config.observerRange);
        return true;
    }

    public static void tick(ServerWorld world) {
        ServerConfig config = ServerConfig.get();
        List<Event> events = ACTIVE.get(world);
        if (events != null) {
            events.removeIf(event -> {
                int age = (int)(world.getTime() - event.started);
                if (age >= event.sequence.end()) return true;
                if (age == event.sequence.impact() && event.terrain && config.modifyTerrain) {
                    ServerPlayerEntity owner = world.getServer().getPlayerManager().getPlayer(event.initiator);
                    if (owner != null && owner.getServerWorld() == world && owner.hasPermissionLevel(2)
                        && !TerrainJournal.get(world).start(event.id, event.target, event.seed, config)) {
                        owner.sendMessage(Text.translatable("stellar_remote.feedback.terrain_busy"), true);
                    }
                }
                if (age > 0 && age % 16 == 0) send(world, event, age, config.observerRange);
                return false;
            });
            if (events.isEmpty()) ACTIVE.remove(world);
        }
        TerrainJournal.get(world).tick(world, config);
    }

    private static void send(ServerWorld world, Event event, int age, int range) {
        var packet = new SequencePacket(event.id, event.initiator, world.getRegistryKey().getValue(),
            event.origin, event.seed, age, event.sequence.cinematicTicks(), event.scale);
        for (ServerPlayerEntity player : world.getPlayers()) {
            if ((player.getUuid().equals(event.initiator) || player.squaredDistanceTo(event.origin) <= (double) range * range)
                && ServerPlayNetworking.canSend(player, SequencePacket.CHANNEL)) {
                ServerPlayNetworking.send(player, SequencePacket.CHANNEL, packet.encode());
            }
        }
    }

    public static void clear() {
        ACTIVE.clear();
    }
}
