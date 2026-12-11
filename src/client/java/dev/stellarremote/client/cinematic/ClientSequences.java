package dev.stellarremote.client.cinematic;

import dev.stellarremote.client.audio.SequenceAudio;
import dev.stellarremote.client.config.ClientConfig;
import dev.stellarremote.events.Sequence;
import dev.stellarremote.net.SequencePacket;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class ClientSequences {
    public static final class Active {
        public final SequencePacket packet;
        public final Sequence sequence;
        private int age;
        private int lastCue;

        private Active(SequencePacket packet) {
            this.packet = packet;
            sequence = new Sequence(packet.cinematicTicks());
            age = packet.age();
            lastCue = age < 3 ? -1 : age - 1;
        }

        public float age(float delta) { return age + delta; }
        public Vec3d origin() { return packet.origin(); }
        public boolean owner(MinecraftClient client) {
            return client.player != null && packet.initiator().equals(client.player.getUuid());
        }

        private void sync(int serverAge) {
            if (Math.abs(serverAge - age) > 2) age = serverAge;
        }

        private void tick(MinecraftClient client) {
            if (age >= lastCue) {
                SequenceAudio.update(client, this, lastCue, age);
                lastCue = age;
            }
            age++;
        }
    }

    private static final Map<UUID, Active> ACTIVE = new LinkedHashMap<>();
    private static ClientWorld world;

    private ClientSequences() {}

    public static void receive(MinecraftClient client, SequencePacket packet) {
        refreshWorld(client);
        if (!packet.valid() || world == null || !packet.dimension().equals(world.getRegistryKey().getValue())) return;
        Active existing = ACTIVE.get(packet.id());
        if (existing != null) {
            existing.sync(packet.age());
        } else if (ACTIVE.size() < 12) {
            ACTIVE.put(packet.id(), new Active(packet));
        }
    }

    public static void tick(MinecraftClient client) {
        refreshWorld(client);
        ACTIVE.values().removeIf(active -> active.age >= active.sequence.end());
        ACTIVE.values().forEach(active -> active.tick(client));
    }

    private static void refreshWorld(MinecraftClient client) {
        if (world != client.world) {
            clear(client);
            world = client.world;
        }
    }

    public static void clear(MinecraftClient client) {
        ACTIVE.clear();
        world = null;
        SequenceAudio.clear(client.getSoundManager());
    }

    public static Collection<Active> all() { return ACTIVE.values(); }

    public static Active owned(MinecraftClient client) {
        for (Active event : ACTIVE.values()) {
            if (event.owner(client)) return event;
        }
        return null;
    }

    public static float cinematic(MinecraftClient client, Active active, float delta) {
        if (active == null || client.player == null || !client.player.isAlive()
            || !ClientConfig.get().cinematic || active.sequence.cinematicTicks() == 0) return 0;
        float age = active.age(delta);
        int end = active.sequence.beamStart();
        int transition = Math.min(18, active.sequence.cinematicTicks() / 4);
        return Sequence.smooth(Sequence.CHARGE, Sequence.CHARGE + transition, age)
            * (1 - Sequence.smooth(end - transition, end, age));
    }

    public static float impactShake(Vec3d camera, float delta) {
        float power = 0;
        for (Active active : ACTIVE.values()) {
            float age = active.age(delta) - active.sequence.impact();
            if (age < 0 || age > 28) continue;
            float distance = (float) Math.sqrt(active.origin().squaredDistanceTo(camera));
            power = Math.max(power, Math.max(0, 1 - distance / 105) * (1 - age / 28));
        }
        return power;
    }
}
