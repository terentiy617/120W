package dev.stellarremote.client.audio;

import dev.stellarremote.audio.StellarSounds.Cue;
import dev.stellarremote.client.cinematic.ClientSequences.Active;
import dev.stellarremote.client.config.ClientConfig;
import dev.stellarremote.events.Sequence;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;

public final class SequenceAudio {
    private static final List<SoundInstance> OWNED_SOUNDS = new ArrayList<>();

    private SequenceAudio() {}

    public static void update(MinecraftClient client, Active event, int before, int now) {
        SoundManager manager = client.getSoundManager();
        OWNED_SOUNDS.removeIf(sound -> !manager.isPlaying(sound));
        boolean owner = event.owner(client);
        if (owner && crossed(0, before, now)) play(client, event, Cue.ACTIVATE, 0.95f, true);
        if (crossed(5, before, now)) play(client, event, Cue.CHARGE, 0.62f, owner);
        if (crossed(37, before, now)) play(client, event, Cue.STAR, 0.56f, owner);
        if (owner && ClientConfig.get().cinematic && event.sequence.cinematicTicks() > 0) {
            if (crossed(Sequence.CHARGE, before, now)) {
                play(client, event, Cue.SPACE, 0.60f, true);
                play(client, event, Cue.TRANSIT, 0.62f, true);
            }
            if (crossed(event.sequence.beamStart() - 13, before, now)) {
                stopCinematic(manager);
                play(client, event, Cue.STAR, 0.35f, true);
            }
        }
        if (crossed(event.sequence.beamStart() + 6, before, now)) play(client, event, Cue.BEAM, 0.95f, false);
        if (crossed(event.sequence.residualStart(), before, now)) play(client, event, Cue.RESIDUAL, 0.55f, false);
    }

    private static boolean crossed(int tick, int before, int now) {
        return tick > before && tick <= now;
    }

    private static void play(MinecraftClient client, Active active, Cue cue, float gain, boolean relative) {
        float volume = ClientConfig.get().volume * gain;
        if (volume <= 0 || client.player == null) return;
        double distance = client.player.getPos().distanceTo(active.origin());
        if (!relative && distance > ClientConfig.get().renderDistance) return;
        var origin = active.origin();
        var sound = new PositionedSoundInstance(cue.sound.getId(), SoundCategory.PLAYERS, volume, 1,
            Random.create(), false, 0, relative ? SoundInstance.AttenuationType.NONE : SoundInstance.AttenuationType.LINEAR,
            relative ? 0 : origin.x, relative ? 0 : origin.y, relative ? 0 : origin.z, relative);
        client.getSoundManager().play(sound);
        OWNED_SOUNDS.add(sound);
    }

    private static void stopCinematic(SoundManager manager) {
        OWNED_SOUNDS.removeIf(sound -> {
            if (!sound.getId().equals(Cue.SPACE.sound.getId()) && !sound.getId().equals(Cue.TRANSIT.sound.getId())) return false;
            manager.stop(sound);
            return true;
        });
    }

    public static void clear(SoundManager manager) {
        OWNED_SOUNDS.forEach(manager::stop);
        OWNED_SOUNDS.clear();
    }
}
