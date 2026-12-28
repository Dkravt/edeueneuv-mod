package com.dksmp.edeueneuv;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class EdeConfig {
    public static int eyeSpeed = 20;
    public static int eyeSeconds = 8;
    public static int sandMaxSpeed = 30;
    public static int sandGhosts = 12;
    public static int sandTrailGhosts = 28;
    public static boolean passiveDodge = true;
    public static boolean realArrowCam = true;
    public static boolean showSandevistanModel = true;
    public static int sandevistanHudX = 8;
    /** 0 normal, 1 transparent, 2 ultra-transparent, 3 hidden. */
    public static int sandHudMode = 0;
    public static int rewindUses = 0;
    public static int timeStopDuration = 10;
    public static boolean timeStopAutoCommands = true;
    public static boolean timeStopVisuals = true;
    public static boolean timeStopClockSound = true;
    public static int timeStopVisualIntensity = 70;
    /** HUD coordinates normalized to the available screen area (0..1000). */
    public static int timeStopHudX = 500;
    public static int timeStopHudY = 80;
    public static int timeStopClockSize = 2;
    public static int worldTeleportRange = 15;
    public static int moodyHudX = 8;
    public static int moodyHudY = 8;
    /** Build id persists across world/server/game restarts. */
    public static String activeBuild = "standard";
    /** Wheel selection: 0 D4C, 1 Requiem, 2 Black Hole, 3 Non Limits. */
    public static int selectedBuild = 0;
    public static boolean d4cBlink = true;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static class Data {
        int eyeSpeed = 20, eyeSeconds = 8, sandMaxSpeed = 30, sandGhosts = 12, sandTrailGhosts = 28;
        boolean realArrowCam = true, passiveDodge = true, showSandevistanModel = true;
        int sandevistanHudX = 8, rewindUses = 0, sandHudMode = 0;
        int timeStopDuration = 10, timeStopVisualIntensity = 70;
        int timeStopHudX = 500, timeStopHudY = 80, timeStopClockSize = 2;
        int worldTeleportRange = 15;
        int moodyHudX = 8, moodyHudY = 8;
        String activeBuild = "standard";
        int selectedBuild = 0;
        boolean d4cBlink = true;
        boolean timeStopAutoCommands = true, timeStopVisuals = true, timeStopClockSound = true;
    }
    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("edeueneuv.json"); }

    public static void load() {
        Path p = path();
        if (!Files.exists(p)) { save(); return; }
        try {
            Data d = GSON.fromJson(Files.readString(p), Data.class);
            if (d != null) {
                eyeSpeed=clamp(d.eyeSpeed,5,60); eyeSeconds=clamp(d.eyeSeconds,2,20);
                sandMaxSpeed=clamp(d.sandMaxSpeed,5,30); sandGhosts=clamp(d.sandGhosts,4,20);
                sandTrailGhosts=clamp(d.sandTrailGhosts,20,36); realArrowCam=d.realArrowCam;
                passiveDodge=d.passiveDodge; showSandevistanModel=d.showSandevistanModel;
                sandevistanHudX=clamp(d.sandevistanHudX,0,500); sandHudMode=clamp(d.sandHudMode,0,3);
                rewindUses=Math.max(0,d.rewindUses);
                timeStopDuration=clamp(d.timeStopDuration,1,30);
                timeStopAutoCommands=d.timeStopAutoCommands;
                timeStopVisuals=d.timeStopVisuals;
                timeStopClockSound=d.timeStopClockSound;
                timeStopVisualIntensity=clamp(d.timeStopVisualIntensity,10,100);
                timeStopHudX=clamp(d.timeStopHudX,0,1000);
                timeStopHudY=clamp(d.timeStopHudY,0,1000);
                timeStopClockSize=clamp(d.timeStopClockSize,1,5);
                worldTeleportRange=clamp(d.worldTeleportRange,1,30);
                moodyHudX=clamp(d.moodyHudX,0,1000); moodyHudY=clamp(d.moodyHudY,0,1000);
                activeBuild = d.activeBuild == null || d.activeBuild.isBlank() ? "standard" : d.activeBuild;
                selectedBuild = clamp(d.selectedBuild, 0, 3);
                d4cBlink = d.d4cBlink;
            }
        } catch (Exception ignored) { }
    }

    public static void save() {
        Data d=new Data(); d.eyeSpeed=eyeSpeed; d.eyeSeconds=eyeSeconds; d.sandMaxSpeed=sandMaxSpeed;
        d.sandGhosts=sandGhosts; d.sandTrailGhosts=sandTrailGhosts; d.realArrowCam=realArrowCam;
        d.passiveDodge=passiveDodge; d.showSandevistanModel=showSandevistanModel;
        d.sandevistanHudX=sandevistanHudX; d.sandHudMode=sandHudMode; d.rewindUses=rewindUses;
        d.timeStopDuration=timeStopDuration; d.timeStopAutoCommands=timeStopAutoCommands;
        d.timeStopVisuals=timeStopVisuals; d.timeStopClockSound=timeStopClockSound;
        d.timeStopVisualIntensity=timeStopVisualIntensity;
        d.timeStopHudX=timeStopHudX; d.timeStopHudY=timeStopHudY; d.timeStopClockSize=timeStopClockSize;
        d.worldTeleportRange=worldTeleportRange;
        d.moodyHudX=moodyHudX; d.moodyHudY=moodyHudY; d.activeBuild=activeBuild;
        d.selectedBuild=selectedBuild; d.d4cBlink=d4cBlink;
        try { Files.writeString(path(),GSON.toJson(d)); } catch(IOException ignored) { }
    }

    private static int clamp(int v,int min,int max){ return Math.max(min,Math.min(max,v)); }
    private EdeConfig() {}
}
