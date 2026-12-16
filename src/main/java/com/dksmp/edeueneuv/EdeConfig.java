package com.dksmp.edeueneuv;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Настройки мода. Файл: папка config/edeueneuv.json */
public final class EdeConfig {

    /** Скорость зелёной стрелы-глаза в блоках в секунду (5..60). */
    public static int eyeSpeed = 20;
    /** Сколько секунд максимум летит глаз (2..20). */
    public static int eyeSeconds = 8;
    /** Максимальная скорость Сандевистана в блоках в секунду (5..30). Разгон идёт от 5. */
    public static int sandMaxSpeed = 30;
    /** Сколько копий сохраняет пассивное уклонение (4..20), как в прежней версии. */
    public static int sandGhosts = 12;
    /** Сколько копий отображает шлейф Сандевистана (20..36). */
    public static int sandTrailGhosts = 28;
    /** Пассивный уворот: от летящих в тебя стрел и снарядов отскакиваешь в сторону. */
    public static boolean passiveDodge = true;
    /** Камера от лица настоящей стрелы, когда стреляешь из лука со стрелами. */
    public static boolean realArrowCam = true;
    /** Сколько раз уже использовали возврат по кнопке X (каждый 30-й раз играет особый звук). */
    public static int rewindUses = 0;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static class Data {
        int eyeSpeed = 20;
        int eyeSeconds = 8;
        int sandMaxSpeed = 30;
        int sandGhosts = 12;
        int sandTrailGhosts = 28;
        boolean realArrowCam = true;
        boolean passiveDodge = true;
        int rewindUses = 0;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("edeueneuv.json");
    }

    public static void load() {
        Path p = path();
        if (!Files.exists(p)) {
            save();
            return;
        }
        try {
            Data d = GSON.fromJson(Files.readString(p), Data.class);
            if (d != null) {
                eyeSpeed = clamp(d.eyeSpeed, 5, 60);
                eyeSeconds = clamp(d.eyeSeconds, 2, 20);
                sandMaxSpeed = clamp(d.sandMaxSpeed, 5, 30);
                sandGhosts = clamp(d.sandGhosts, 4, 20);
                sandTrailGhosts = clamp(d.sandTrailGhosts, 20, 36);
                realArrowCam = d.realArrowCam;
                passiveDodge = d.passiveDodge;
                rewindUses = Math.max(0, d.rewindUses);
            }
        } catch (Exception e) {
            // Битый файл настроек: остаёмся на значениях по умолчанию
        }
    }

    public static void save() {
        Data d = new Data();
        d.eyeSpeed = eyeSpeed;
        d.eyeSeconds = eyeSeconds;
        d.sandMaxSpeed = sandMaxSpeed;
        d.sandGhosts = sandGhosts;
        d.sandTrailGhosts = sandTrailGhosts;
        d.realArrowCam = realArrowCam;
        d.passiveDodge = passiveDodge;
        d.rewindUses = rewindUses;
        try {
            Files.writeString(path(), GSON.toJson(d));
        } catch (IOException e) {
            // Не получилось сохранить: не страшно
        }
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private EdeConfig() {}
}
