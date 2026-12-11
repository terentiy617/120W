package dev.stellarremote.net;

import dev.stellarremote.StellarRemote;
import dev.stellarremote.events.Sequence;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.util.UUID;

public record SequencePacket(UUID id, UUID initiator, Identifier dimension, Vec3d origin, long seed,
                             int age, int cinematicTicks, float scale) {
    public static final Identifier CHANNEL = StellarRemote.id("sequence_v1");

    public PacketByteBuf encode() {
        var buffer = PacketByteBufs.create();
        buffer.writeUuid(id);
        buffer.writeUuid(initiator);
        buffer.writeIdentifier(dimension);
        buffer.writeDouble(origin.x);
        buffer.writeDouble(origin.y);
        buffer.writeDouble(origin.z);
        buffer.writeLong(seed);
        buffer.writeVarInt(age);
        buffer.writeVarInt(cinematicTicks);
        buffer.writeFloat(scale);
        return buffer;
    }

    public static SequencePacket decode(PacketByteBuf buffer) {
        return new SequencePacket(buffer.readUuid(), buffer.readUuid(), buffer.readIdentifier(),
            new Vec3d(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()), buffer.readLong(),
            buffer.readVarInt(), buffer.readVarInt(), buffer.readFloat());
    }

    public boolean valid() {
        return (cinematicTicks == 0 || cinematicTicks >= 40 && cinematicTicks <= 300)
            && age >= 0 && age < new Sequence(cinematicTicks).end()
            && Float.isFinite(scale) && scale >= 0.4f && scale <= 2
            && Double.isFinite(origin.x) && Double.isFinite(origin.y) && Double.isFinite(origin.z);
    }
}
