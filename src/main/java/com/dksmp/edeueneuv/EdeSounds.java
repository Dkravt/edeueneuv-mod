package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;

public final class EdeSounds {
    // Short electrical crackle for Sandevistan activation and a slowed mechanical
    // release for deactivation. No beacon/anchor sounds are used for these abilities.
    public static final SoundEvent ON = SoundEvents.BLOCK_REDSTONE_TORCH_BURNOUT;
    public static final SoundEvent OFF = SoundEvents.BLOCK_PISTON_CONTRACT;
    public static final SoundEvent POINT = SoundEvent.of(Identifier.of("edeueneuv", "point"));
    public static final SoundEvent REWIND = SoundEvent.of(Identifier.of("edeueneuv", "rewind"));
    public static final SoundEvent REWIND_A = SoundEvent.of(Identifier.of("edeueneuv", "rewind_a"));
    public static final SoundEvent REWIND_B = SoundEvent.of(Identifier.of("edeueneuv", "rewind_b"));
    private static final SoundEvent DODGE_ON = SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE;\n    private static final SoundEvent DODGE_STEP = SoundEvents.ENTITY_ENDER_DRAGON_FLAP;\n    private static final SoundEvent TIME_TICK = SoundEvents.BLOCK_NOTE_BLOCK_HAT.value();
    private static final SoundEvent TIME_BREAK = SoundEvents.BLOCK_GLASS_BREAK;

    private static final java.util.Random RNG = new java.util.Random();
    private static final float[] TIME_PITCHES = {0.92f, 0.76f, 0.58f, 0.38f};
    private static final int[] TIME_INTERVALS = {5, 7, 10, 13};
    private static int timeStopStage = -1;
    private static int timeStopDelay = 0;
    private static int teleportStage = -1;
    private static int teleportDelay = 0;

    public static SoundEvent random30() {
        return RNG.nextBoolean() ? REWIND_A : REWIND_B;
    }

    public static void play(MinecraftClient client, SoundEvent sound) {
        play(client, sound, 1.0f, 1.0f);
    }

    public static void play(MinecraftClient client, SoundEvent sound, float volume, float pitch) {
        if (client == null) return;
        client.getSoundManager().play(PositionedSoundInstance.master(sound, volume, pitch));
    }

    public static void playDodgeOn(MinecraftClient client) {\n        play(client, DODGE_ON, 0.85f, 1.0f);\n    }\n\n    public static void playDodgeStep(MinecraftClient client) {\n        play(client, DODGE_STEP, 0.55f, 1.15f);\n    }\n\n    public static void playSandevistanOn(MinecraftClient client) {
        play(client, ON, 0.82f, 1.12f);
    }

    public static void playSandevistanOff(MinecraftClient client) {
        play(client, OFF, 0.85f, 0.52f);
    }

    /** Короткий маятниковый щелчок для телепорта The World. */
    public static void playWorldTeleport(MinecraftClient client) {
        teleportStage = 0;
        teleportDelay = 4;
        play(client, TIME_TICK, 0.95f, 1.0f);
    }

    /** A short clock sequence that progressively slows, then ends with a glass-like snap. */
    public static void startTimeStop(MinecraftClient client) {
        cancelTimeStopSequence();
        play(client, TIME_TICK, 0.82f, 1.12f);
        timeStopStage = 0;
        timeStopDelay = 4;
    }

    public static void tick(MinecraftClient client) {
        if (timeStopStage >= 0 && --timeStopDelay <= 0) {
            if (timeStopStage < TIME_PITCHES.length) {
                play(client, TIME_TICK, 0.9f, TIME_PITCHES[timeStopStage]);
                timeStopDelay = TIME_INTERVALS[timeStopStage];
                timeStopStage++;
            } else {
                play(client, TIME_BREAK, 0.9f, 0.72f);
                timeStopStage = -1;
                timeStopDelay = 0;
            }
        }
        if (teleportStage >= 0 && --teleportDelay <= 0) {
            if (teleportStage == 0) {
                play(client, TIME_TICK, 0.78f, 0.58f);
                teleportStage = 1;
                teleportDelay = 5;
            } else {
                play(client, TIME_BREAK, 0.72f, 0.88f);
                teleportStage = -1;
                teleportDelay = 0;
            }
        }
    }

    public static void cancelTimeStopSequence() {
        timeStopStage = -1;
        timeStopDelay = 0;
        teleportStage = -1;
        teleportDelay = 0;
    }

    private EdeSounds() {}
}
