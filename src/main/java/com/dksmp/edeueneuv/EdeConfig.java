package com.dksmp.edeueneuv;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Настройки мода. Файл: папка config/edeueneuv.json */
public final class EdeConfig {
    public static int eyeSpeed = 20;
    public static int eyeSeconds = 8;
    public static int sandMaxSpeed = 30;
    public static int sandGhosts = 12;
    public static int sandTrailGhosts = 28;
    public static boolean passiveDodge = true;
    public static boolean realArrowCam = true;
    public static int rewindUses = 0;
    /** Выбранный билд колеса: 0 D4C, 1 Requiem, 2 Black Hole, 3 Non Limits. */
    public static int selectedBuild = 0;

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
        int selectedBuild = 0;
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
                selectedBuild = clamp(d.selectedBuild, 0, 3);
            }
        } catch (Exception e) {
            // Битый файл настроек: остаёмся на значениях по умолчанию.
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
        d.selectedBuild = selectedBuild;
        try {
            Files.writeString(path(), GSON.toJson(d));
        } catch (IOException e) {
            // Не получилось сохранить: не страшно.
        }
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private EdeConfig() {}
}
