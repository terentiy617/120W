package dev.stellarremote.audio;

import dev.stellarremote.StellarRemote;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;

public final class StellarSounds {
    public enum Cue {
        ACTIVATE("activate"), CHARGE("charge"), SPACE("space"), TRANSIT("transit"),
        STAR("star"), BEAM("beam"), RESIDUAL("residual");

        public final SoundEvent sound;

        Cue(String path) {
            sound = SoundEvent.of(StellarRemote.id(path));
        }
    }

    private StellarSounds() {}

    public static void register() {
        for (Cue cue : Cue.values()) Registry.register(Registries.SOUND_EVENT, cue.sound.getId(), cue.sound);
    }
}
