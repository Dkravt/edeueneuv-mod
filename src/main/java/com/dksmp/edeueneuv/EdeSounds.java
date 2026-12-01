package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** Свои звуки мода (файлы лежат в assets/edeueneuv/sounds, описаны в sounds.json). */
public final class EdeSounds {

    /** Поставил точку возврата (часы). */
    public static final SoundEvent POINT = SoundEvent.of(Identifier.of("edeueneuv", "point"));
    /** Возврат по пути (кнопка X). */
    public static final SoundEvent REWIND = SoundEvent.of(Identifier.of("edeueneuv", "rewind"));
    /** Каждый 30-й возврат по кнопке X. */
    public static final SoundEvent REWIND_30 = SoundEvent.of(Identifier.of("edeueneuv", "rewind30"));

    public static void play(MinecraftClient client, SoundEvent sound) {
        client.getSoundManager().play(PositionedSoundInstance.master(sound, 1.0f));
    }

    private EdeSounds() {}
}
