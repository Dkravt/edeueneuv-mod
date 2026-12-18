package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;

/** Свои звуки мода (файлы лежат в assets/edeueneuv/sounds, описаны в sounds.json). */
public final class EdeSounds {

    /** Включение Сандевистана. */
    public static final SoundEvent ON = SoundEvents.BLOCK_BEACON_ACTIVATE;
    /** Выключение Сандевистана. */
    public static final SoundEvent OFF = SoundEvents.BLOCK_BEACON_DEACTIVATE;

    /** Поставил точку возврата (часы). */
    public static final SoundEvent POINT = SoundEvent.of(Identifier.of("edeueneuv", "point"));
    /** Возврат по пути (кнопка X), обычное использование: звук 4. */
    public static final SoundEvent REWIND = SoundEvent.of(Identifier.of("edeueneuv", "rewind"));
    /** Каждый 30-й возврат по кнопке X: с шансом 50 на 50 один из двух звуков (ss1 или ss2). */
    public static final SoundEvent REWIND_A = SoundEvent.of(Identifier.of("edeueneuv", "rewind_a"));
    public static final SoundEvent REWIND_B = SoundEvent.of(Identifier.of("edeueneuv", "rewind_b"));

    private static final java.util.Random RNG = new java.util.Random();

    /** Особый звук 30-го использования: ss1 или ss2, поровну. */
    public static SoundEvent random30() {
        return RNG.nextBoolean() ? REWIND_A : REWIND_B;
    }

    public static void play(MinecraftClient client, SoundEvent sound) {
        client.getSoundManager().play(PositionedSoundInstance.master(sound, 1.0f));
    }

    private EdeSounds() {}
}
