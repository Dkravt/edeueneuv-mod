package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;

public final class EdeSounds {
    public static final SoundEvent ON = SoundEvents.BLOCK_BEACON_ACTIVATE;
    public static final SoundEvent OFF = SoundEvents.BLOCK_BEACON_DEACTIVATE;
    public static final SoundEvent POINT = SoundEvent.of(Identifier.of("edeueneuv", "point"));
    public static final SoundEvent REWIND = SoundEvent.of(Identifier.of("edeueneuv", "rewind"));
    public static final SoundEvent REWIND_A = SoundEvent.of(Identifier.of("edeueneuv", "rewind_a"));
    public static final SoundEvent REWIND_B = SoundEvent.of(Identifier.of("edeueneuv", "rewind_b"));
    public static final SoundEvent TIME_START = SoundEvents.BLOCK_BEACON_ACTIVATE;
    public static final SoundEvent TIME_TICK = SoundEvents.BLOCK_NOTE_BLOCK_HAT.value();

    private static final java.util.Random RNG = new java.util.Random();

    public static SoundEvent random30() {
        return RNG.nextBoolean() ? REWIND_A : REWIND_B;
    }

    public static void play(MinecraftClient client, SoundEvent sound) {
        client.getSoundManager().play(PositionedSoundInstance.master(sound, 1.0f));
    }

    public static void playTick(MinecraftClient client) {
        client.getSoundManager().play(PositionedSoundInstance.master(TIME_TICK, 0.72f, 0.75f));
    }

    private EdeSounds() {}
}
